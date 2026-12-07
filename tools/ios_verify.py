#!/usr/bin/env python3
"""Boot/install/launch/screenshot an already-built native app; never fake iOS on Linux."""
import argparse
import hashlib
import json
import os
import platform
import plistlib
import re
import shutil
import struct
import subprocess
import sys
import time
from pathlib import Path

BUNDLE = "com.ariadne.app"


def version(value):
    return tuple(int(n) for n in re.findall(r"\d+", value))


def iphone_rank(name):
    match = re.match(r"^iPhone\s+(\d+)(?:\s+(.*))?$", name)
    if not match:
        return (0, 0, 0)
    number = int(match.group(1))
    suffix = (match.group(2) or "").strip()
    variant = {"": 4, "Plus": 3, "Pro": 2, "Pro Max": 1}.get(suffix, 0)
    return (1, number, variant)


def choose_device(runtimes, devices):
    """Use an installed, available iOS >=17.2 runtime, preferring numbered iPhones (and iPhone 16) over iPhone Air."""
    candidates = []
    for runtime in runtimes.get("runtimes", []):
        identifier = runtime.get("identifier", "")
        if (not runtime.get("isAvailable") or ".iOS-" not in identifier
                or version(runtime.get("version", "0")) < (17, 2)):
            continue
        for device in devices.get("devices", {}).get(identifier, []):
            name = device.get("name", "")
            if device.get("isAvailable") and name.startswith("iPhone") and device.get("udid"):
                candidates.append((version(runtime["version"]), name == "iPhone 16", iphone_rank(name), name,
                                   {**device, "runtime": identifier, "runtime_version": runtime["version"]}))
    if not candidates:
        raise RuntimeError("No available iPhone simulator with iOS 17.2+. Install an iOS runtime in Xcode.")
    return max(candidates, key=lambda item: item[:4])[4]


class Commands:
    def __init__(self, log):
        self.log = log

    def run(self, args, *, timeout=60, check=True):
        with self.log.open("a") as log:
            log.write("\n$ " + " ".join(args) + "\n")
            log.flush()
            try:
                result = subprocess.run(args, text=True, stdout=subprocess.PIPE,
                                        stderr=subprocess.STDOUT, timeout=timeout)
            except subprocess.TimeoutExpired as error:
                output = error.stdout or b""
                if isinstance(output, bytes):
                    output = output.decode(errors="replace")
                log.write(output + f"\nTIMEOUT after {timeout}s\n")
                if check:
                    raise RuntimeError(f"Timed out after {timeout}s: {' '.join(args)}") from error
                return subprocess.CompletedProcess(args, 124, output)
            log.write(result.stdout)
            log.write(f"\nexit={result.returncode}\n")
        if check and result.returncode:
            raise RuntimeError(f"Command failed ({result.returncode}): {' '.join(args)}\n{result.stdout[-3000:]}")
        return result


def create_device(commands, template):
    # A disposable simulator avoids reusing old app data or erasing somebody's
    # existing simulator when this script is run locally.
    result = commands.run(["xcrun", "simctl", "create", "Ariadne launch verification",
                           template.get("deviceTypeIdentifier") or template["name"], template["runtime"]])
    udid = result.stdout.strip()
    if not re.fullmatch(r"[0-9A-Fa-f]{8}(?:-[0-9A-Fa-f]{4}){3}-[0-9A-Fa-f]{12}", udid):
        raise RuntimeError("simctl create did not return a simulator UDID")
    return udid


def destroy_device(commands, udid):
    commands.run(["xcrun", "simctl", "shutdown", udid], timeout=60, check=False)
    deleted = commands.run(["xcrun", "simctl", "delete", udid], timeout=60, check=False)
    if deleted.returncode != 0:
        # If CoreSimulator wedged during a failed data migration, restart the service
        # so the half-booted simulator can be shut down and removed cleanly.
        commands.run(["killall", "-9", "com.apple.CoreSimulator.CoreSimulatorService"], timeout=15, check=False)
        commands.run(["xcrun", "simctl", "shutdown", udid], timeout=30, check=False)
        commands.run(["xcrun", "simctl", "delete", udid], timeout=30, check=False)


def boot_device(commands, udid, attempts=3, sleep=time.sleep, replace_device=None):
    current = udid
    for attempt in range(1, attempts + 1):
        # Equivalent to boot || true ONLY here: already-booted and transient boot
        # errors are tolerated, but readiness must succeed; failure is never green.
        commands.run(["xcrun", "simctl", "boot", current], timeout=60, check=False)
        ready = commands.run(["xcrun", "simctl", "bootstatus", current, "-b"], timeout=180, check=False)
        # Observed on Xcode 26.6/iOS 26.5: bootstatus can exit zero with
        # terminal Status=3, "Data Migration Failed". That is not readiness.
        migration_failed = "data migration failed" in ready.stdout.lower()
        if ready.returncode == 0 and not migration_failed:
            return attempt if replace_device is None else (attempt, current)
        if attempt < attempts:
            if replace_device is not None:
                # Never reuse a simulator whose CoreSimulator container failed migration or
                # timed out shutting down: rebooting a stuck "Booted" device makes the next
                # bootstatus return 0 immediately ("Device already booted, nothing to do").
                destroy_device(commands, current)
                sleep(3)
                current = replace_device()
            else:
                commands.run(["xcrun", "simctl", "shutdown", current], timeout=60, check=False)
                if migration_failed:
                    commands.run(["xcrun", "simctl", "erase", current], timeout=60, check=False)
                sleep(3)
    raise RuntimeError(f"Simulator {current} did not become ready after {attempts} bounded attempts")


def validate_app(app):
    with (app / "Info.plist").open("rb") as file:
        info = plistlib.load(file)
    if info.get("CFBundleIdentifier") != BUNDLE:
        raise RuntimeError("Refusing to install a different app bundle")
    executable = info.get("CFBundleExecutable", "")
    if not executable or Path(executable).name != executable or not (app / executable).is_file():
        raise RuntimeError("Built app executable is missing")


def assert_app_alive(commands, pid):
    # launchctl list only enumerates launchd services in its current domain. A
    # RunningBoard-managed UIKit process need not be listed there on newer iOS.
    # simctl returns the host PID: inspect that exact process and executable,
    # rejecting zombies/stopped processes and PID reuse by another application.
    process = commands.run(["/bin/ps", "-ww", "-p", pid, "-o", "pid=,stat=,command="], check=False)
    match = re.match(r"^\s*" + re.escape(pid) + r"\s+(\S+)\s+(.+)$", process.stdout.strip())
    if (process.returncode != 0 or not match or any(state in match.group(1) for state in "ZXT")
            or not re.search(r"(?:^|/)Ariadne\.app/Ariadne(?:\s|$)", match.group(2))):
        raise RuntimeError(f"Ariadne PID {pid} is not a live app process; refusing a misleading screenshot: {process.stdout.strip()}")
    return process.stdout.strip()


def launch_and_capture(commands, udid, app, screenshot, sleep=time.sleep):
    commands.run(["xcrun", "simctl", "install", udid, str(app)], timeout=120)
    output_dir = screenshot.parent
    stdout_path = output_dir / "app-stdout.log"
    stderr_path = output_dir / "app-stderr.log"
    stdout_path.write_text("")
    stderr_path.write_text("")
    launch = commands.run([
        "xcrun", "simctl", "launch", "--terminate-running-process",
        f"--stdout={stdout_path}", f"--stderr={stderr_path}", udid, BUNDLE,
    ], timeout=180)
    match = re.search(re.escape(BUNDLE) + r":\s*(\d+)", launch.stdout)
    if not match:
        raise RuntimeError("simctl launch did not return an application PID")
    pid = match.group(1)
    sleep(6)  # real first-run UI, not a seeded/model-mutated screenshot route
    process_before = assert_app_alive(commands, pid)
    commands.run(["xcrun", "simctl", "io", udid, "screenshot", "--type=png", str(screenshot)])
    try:
        process_after = assert_app_alive(commands, pid)
    except RuntimeError:
        screenshot.unlink(missing_ok=True)
        raise
    data = screenshot.read_bytes()
    if len(data) < 33 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
        raise RuntimeError("simctl did not produce a PNG screenshot")
    width, height = struct.unpack(">II", data[16:24])
    if min(width, height) < 100:
        raise RuntimeError("Simulator screenshot is unexpectedly small")
    return {"pid": int(pid), "process_before_capture": process_before,
            "process_after_capture": process_after, "screenshot": screenshot.name, "width": width, "height": height,
            "sha256": hashlib.sha256(data).hexdigest()}


def copy_crash_reports(output, started_at, udid, home=None, extra_roots=None):
    home = home or Path.home()
    roots = [home / "Library/Logs/DiagnosticReports"]
    if extra_roots is None:
        roots.append(Path("/Library/Logs/DiagnosticReports"))
    else:
        roots.extend(extra_roots)
    if udid:
        roots.append(home / "Library/Developer/CoreSimulator/Devices" / udid / "data/Library/Logs/CrashReporter")
    for root in roots:
        if not root.exists():
            continue
        for report in root.rglob("*Ariadne*"):
            if report.is_file() and report.suffix in (".ips", ".crash") and report.stat().st_mtime >= started_at:
                (output / "crashes").mkdir(exist_ok=True)
                shutil.copy2(report, output / "crashes" / report.name)


def verify(app, output):
    output.mkdir(parents=True, exist_ok=True)
    log = output / "simulator.log"
    log.write_text("")
    screenshot = output / "ios-first-launch.png"
    screenshot.unlink(missing_ok=True)  # never publish stale success from a previous attempt
    evidence = {"status": "failed", "stage": "preflight", "bundle": BUNDLE,
                "source_sha": os.environ.get("GITHUB_SHA", "local"),
                "run_id": os.environ.get("GITHUB_RUN_ID", "local"),
                "runner_arch": platform.machine(), "app": str(app),
                "scope": "First-launch smoke and screenshot; not hardware, interaction or visual correctness proof."}
    commands = Commands(log)
    started_at = time.time()
    udid = None
    try:
        if platform.system() != "Darwin":
            raise RuntimeError("iOS verification requires macOS with Xcode; Linux cannot run an iPhone simulator")
        if platform.machine() != "arm64":
            raise RuntimeError("This app currently targets the arm64 simulator. Select an Apple Silicon macOS runner.")
        validate_app(app)
        evidence["xcode"] = commands.run(["xcodebuild", "-version"]).stdout.strip()
        evidence["stage"] = "select-simulator"
        runtimes = json.loads(commands.run(["xcrun", "simctl", "list", "runtimes", "--json"]).stdout)
        devices = json.loads(commands.run(["xcrun", "simctl", "list", "devices", "available", "--json"]).stdout)
        device = choose_device(runtimes, devices)
        evidence["device_template"] = device
        evidence["stage"] = "create-simulator"
        udid = create_device(commands, device)
        evidence["simulator_udid"] = udid
        evidence["stage"] = "boot"
        attempts, udid = boot_device(
            commands, udid,
            replace_device=lambda: create_device(commands, device),
        )
        evidence["simulator_udid"] = udid
        evidence["boot_attempts"] = attempts
        evidence["stage"] = "install-launch-screenshot"
        evidence.update(launch_and_capture(commands, udid, app, screenshot))
        evidence["stage"] = "complete"
        evidence["status"] = "passed"
        print(f"iOS launch smoke passed: {device['name']} / iOS {device['runtime_version']}; {screenshot}")
        print("Inspect the screenshot before claiming the Compose screen rendered correctly.")
    except Exception as error:
        evidence["error"] = str(error)
        print(f"ios-verify: {error}", file=sys.stderr)
        if os.environ.get("GITHUB_ACTIONS") == "true":
            # Artifacts/log download redirects are unreachable from some review
            # environments. Surface the stage, runtime and command context via
            # check annotations too, before cleanup adds unrelated log lines.
            template = evidence.get("device_template", {})
            detail = (f"iOS {evidence['stage']}: {error}\n"
                      f"{template.get('name', '')} / {template.get('runtime', '')}\n"
                      + log.read_text(errors="replace")[-3000:])
            escaped = detail.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
            print("::error::" + escaped)
    finally:
        # Simulator-local reports must be copied before deleting that simulator.
        try:
            copy_crash_reports(output, started_at, udid)
        except OSError as error:
            evidence["crash_log_error"] = str(error)
        if udid:
            try:
                # Bounded, app-scoped diagnostics on success and failure. Cleanup
                # errors must not replace the actual launch/build failure.
                diagnostics = commands.run([
                    "xcrun", "simctl", "spawn", udid, "log", "show", "--last", "5m",
                    "--style", "compact", "--predicate", 'process == "Ariadne"',
                ], timeout=30, check=False)
                (output / "app.log").write_text(diagnostics.stdout)
                if evidence["status"] != "passed":
                    lifecycle = commands.run([
                        "xcrun", "simctl", "spawn", udid, "log", "show", "--last", "2m",
                        "--style", "compact", "--predicate",
                        '(process == "runningboardd" OR process == "SpringBoard" OR process == "ReportCrash")'
                        ' AND eventMessage CONTAINS[c] "ariadne"',
                    ], timeout=30, check=False)
                    (output / "lifecycle.log").write_text(lifecycle.stdout)
                # CrashReporter can write asynchronously while logs are collected.
                copy_crash_reports(output, started_at, udid)
                destroy_device(commands, udid)
            except Exception as error:
                evidence["cleanup_error"] = str(error)
        (output / "result.json").write_text(json.dumps(evidence, indent=2) + "\n")
    return 0 if evidence["status"] == "passed" else 1


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--app", type=Path, default=Path("build/ios-simulator/Build/Products/Debug-iphonesimulator/Ariadne.app"))
    parser.add_argument("--output", type=Path, default=Path("build/ios-verify"))
    args = parser.parse_args()
    return verify(args.app.resolve(), args.output.resolve())


if __name__ == "__main__":
    sys.exit(main())
