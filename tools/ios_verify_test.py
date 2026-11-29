"""Harness tests with fake subprocess results, not claimed iOS runtime evidence."""
import contextlib
import io
import json
import os
import plistlib
import struct
import subprocess
import tempfile
import unittest
import zlib
from pathlib import Path
from unittest.mock import patch

from ios_verify import BUNDLE, boot_device, choose_device, create_device, launch_and_capture, validate_app, verify, copy_crash_reports, assert_app_alive
from ios_failure_summary import crash_summary


def runtime(v="18.0", available=True):
    return {"identifier": "com.apple.CoreSimulator.SimRuntime.iOS-" + v.replace(".", "-"),
            "version": v, "isAvailable": available}


def device(name="iPhone 16", available=True):
    return {"name": name, "udid": "test-iphone", "isAvailable": available}


def png():
    # A tiny real PNG fixture. This is never published as simulator evidence.
    def chunk(name, data):
        return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name + data))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 160, 300, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress((b"\x00" + b"\xff" * 480) * 300)) + chunk(b"IEND", b""))


class FakeCommands:
    def __init__(self, readiness=(0,), launch=0, alive=True, image=True, dies_after_screenshot=False):
        self.calls = []
        self.readiness = iter(readiness)
        self.launch = launch
        self.alive = alive
        self.image = image
        self.dies_after_screenshot = dies_after_screenshot

    def run(self, args, *, timeout=60, check=True):
        self.calls.append((args, timeout, check))
        code, output = 0, ""
        if "boot" in args:
            code = 149  # includes the common already-booted response
        if "bootstatus" in args:
            code = next(self.readiness)
        if args[:4] == ["xcrun", "simctl", "list", "devices"]:
            output = json.dumps({"devices": {"runtime": [{"udid": "test-iphone", "state": "Shutdown"}]}})
        if "launch" in args:
            code, output = self.launch, f"{BUNDLE}: 1234\n"
        if args[0] == "/bin/ps":
            code = 0 if self.alive else 1
            output = "1234 S /simulator/Applications/Ariadne.app/Ariadne\n" if self.alive else ""
        if "screenshot" in args:
            Path(args[-1]).write_bytes(png() if self.image else b"not an image")
            if self.dies_after_screenshot:
                self.alive = False
        if check and code:
            raise RuntimeError("test command failed")
        return subprocess.CompletedProcess(args, code, output)


class IosVerifyTests(unittest.TestCase):
    def test_prefers_available_iphone16_within_newest_supported_runtime(self):
        old, new = runtime("17.2"), runtime("18.0")
        picked = choose_device({"runtimes": [old, new]}, {"devices": {
            old["identifier"]: [device()], new["identifier"]: [device("iPhone 16 Pro"), device(), device("iPad Pro")],
        }})
        self.assertEqual(picked["name"], "iPhone 16")
        self.assertEqual(picked["runtime_version"], "18.0")

    def test_falls_back_to_installed_iphone_not_unavailable_hardcoded_name(self):
        r = runtime("19.0")
        picked = choose_device({"runtimes": [r]}, {"devices": {r["identifier"]: [device(available=False), device("iPhone 17")]}})
        self.assertEqual(picked["name"], "iPhone 17")

    def test_rejects_missing_old_and_unavailable_runtimes(self):
        for r in [runtime("16.4"), runtime(available=False)]:
            with self.assertRaises(RuntimeError):
                choose_device({"runtimes": [r]}, {"devices": {r["identifier"]: [device()]}})
        with self.assertRaises(RuntimeError):
            choose_device({"runtimes": [runtime()]}, {"devices": {}})

    def test_creates_fresh_simulator_from_selected_type_not_an_existing_device(self):
        with patch.object(FakeCommands, "run") as run:
            run.return_value = subprocess.CompletedProcess([], 0, "11111111-2222-3333-4444-555555555555\n")
            template = {"name": "iPhone 17", "deviceTypeIdentifier": "selected-device-type", "runtime": "selected-runtime"}
            self.assertEqual(create_device(FakeCommands(), template), "11111111-2222-3333-4444-555555555555")
            self.assertEqual(run.call_args.args[0][-2:], ["selected-device-type", "selected-runtime"])
            run.return_value = subprocess.CompletedProcess([], 0, "unexpected output")
            with self.assertRaisesRegex(RuntimeError, "UDID"):
                create_device(FakeCommands(), template)

    def test_already_booted_is_ok_only_when_bootstatus_confirms_readiness(self):
        runner = FakeCommands()
        self.assertEqual(boot_device(runner, "test-iphone", sleep=lambda _: None), 1)
        self.assertTrue(all(call[0][-1] == "-b" for call in runner.calls if "bootstatus" in call[0]))

    def test_boot_retries_transient_failure_then_succeeds(self):
        runner = FakeCommands(readiness=(124, 0))
        self.assertEqual(boot_device(runner, "test-iphone", sleep=lambda _: None), 2)
        self.assertEqual(sum("shutdown" in call[0] for call in runner.calls), 1)

    def test_zero_exit_with_failed_migration_is_retried_not_treated_as_ready(self):
        runner = FakeCommands()
        original = runner.run
        failures = iter([True, False])
        def run(args, **kwargs):
            if "bootstatus" in args:
                runner.calls.append((args, kwargs.get("timeout"), kwargs.get("check")))
                return subprocess.CompletedProcess(args, 0,
                    "Status=3, isTerminal=YES\nData Migration Failed" if next(failures) else "Finished")
            return original(args, **kwargs)
        runner.run = run
        self.assertEqual(boot_device(runner, "test-iphone", sleep=lambda _: None), 2)
        self.assertEqual(sum("shutdown" in call[0] for call in runner.calls), 1)

    def test_failed_shutdown_cannot_turn_failed_migration_into_already_booted_success(self):
        runner = FakeCommands()
        original = runner.run
        def run(args, **kwargs):
            if "bootstatus" in args:
                runner.calls.append((args, 180, False))
                return subprocess.CompletedProcess(args, 0, "Data Migration Failed")
            if "shutdown" in args:
                return subprocess.CompletedProcess(args, 124, "shutdown timed out")
            if args[:4] == ["xcrun", "simctl", "list", "devices"]:
                return subprocess.CompletedProcess(args, 0, json.dumps({"devices": {
                    "runtime": [{"udid": "test-iphone", "state": "Booted"}]}}))
            return original(args, **kwargs)
        runner.run = run
        with self.assertRaisesRegex(RuntimeError, "cannot trust an already-booted retry"):
            boot_device(runner, "test-iphone", sleep=lambda _: None)
        self.assertEqual(sum("bootstatus" in call[0] for call in runner.calls), 1)
        self.assertFalse(any("erase" in call[0] for call in runner.calls))

    def test_migration_retry_erases_only_selected_confirmed_shutdown_device(self):
        runner = FakeCommands()
        original = runner.run
        outputs = iter(["Data Migration Failed", "Finished"])
        def run(args, **kwargs):
            if "bootstatus" in args:
                return subprocess.CompletedProcess(args, 0, next(outputs))
            return original(args, **kwargs)
        runner.run = run
        self.assertEqual(boot_device(runner, "test-iphone", sleep=lambda _: None), 2)
        erase = [args for args, _, _ in runner.calls if "erase" in args]
        self.assertEqual(erase, [["xcrun", "simctl", "erase", "test-iphone"]])
        self.assertLess(next(i for i, call in enumerate(runner.calls) if "shutdown" in call[0]),
                        next(i for i, call in enumerate(runner.calls) if "erase" in call[0]))

    def test_persistent_zero_exit_migration_failure_exhausts_the_bound(self):
        runner = FakeCommands()
        original = runner.run
        def run(args, **kwargs):
            if "bootstatus" in args:
                return subprocess.CompletedProcess(args, 0, "Data Migration Failed")
            return original(args, **kwargs)
        runner.run = run
        with self.assertRaisesRegex(RuntimeError, "3 bounded attempts"):
            boot_device(runner, "test-iphone", sleep=lambda _: None)

    def test_boot_exhaustion_is_failure_not_silent_true(self):
        runner = FakeCommands(readiness=(1, 124, 1))
        with self.assertRaisesRegex(RuntimeError, "3 bounded attempts"):
            boot_device(runner, "test-iphone", sleep=lambda _: None)
        self.assertEqual(sum("bootstatus" in call[0] for call in runner.calls), 3)
        self.assertTrue(all(call[1] <= 180 for call in runner.calls))

    def test_launch_and_png_are_scoped_to_selected_udid(self):
        with tempfile.TemporaryDirectory() as temp:
            runner = FakeCommands()
            evidence = launch_and_capture(runner, "test-iphone", Path(temp) / "Ariadne.app", Path(temp) / "shot.png", sleep=lambda _: None)
            self.assertEqual(evidence["pid"], 1234)
            launch_args = next(args for args, _, _ in runner.calls if "launch" in args)
            self.assertIn(f"--stdout={Path(temp) / 'launch-stdout.log'}", launch_args)
            self.assertIn(f"--stderr={Path(temp) / 'launch-stderr.log'}", launch_args)
            self.assertEqual((evidence["width"], evidence["height"]), (160, 300))
            self.assertTrue(all("test-iphone" in args for args, _, _ in runner.calls if args[0] == "xcrun"))
            probes = [args for args, _, _ in runner.calls if args[0] == "/bin/ps"]
            self.assertEqual(len(probes), 2, "Check the original PID before AND after screenshot")
            self.assertTrue(all(args[args.index("-p") + 1] == "1234" and "-ww" in args for args in probes))
            self.assertFalse(any("booted" in args for args, _, _ in runner.calls))

    def test_launch_failure_or_early_crash_never_produces_success_screenshot(self):
        for runner in [FakeCommands(launch=1), FakeCommands(alive=False), FakeCommands(dies_after_screenshot=True)]:
            with tempfile.TemporaryDirectory() as temp:
                shot = Path(temp) / "shot.png"
                with self.assertRaises(RuntimeError):
                    launch_and_capture(runner, "test-iphone", Path(temp), shot, sleep=lambda _: None)
                self.assertFalse(shot.exists())

    def test_pid_probe_rejects_zombies_stopped_apps_wrong_executables_and_pid_reuse(self):
        for text in ["1234 Z /sim/Ariadne.app/Ariadne", "1234 T /sim/Ariadne.app/Ariadne",
                     "1234 S /sim/SpringBoard", "1234 S /sim/Ariadne.app/AriadneOther",
                     "7777 S /sim/Ariadne.app/Ariadne", ""]:
            with self.subTest(text=text), patch.object(FakeCommands, 'run') as run:
                run.return_value = subprocess.CompletedProcess([], 0, text)
                with self.assertRaisesRegex(RuntimeError, 'not a live app process'):
                    assert_app_alive(FakeCommands(), '1234')
        # A live exact app is sufficient; no launchd service registration is required.
        self.assertIn('Ariadne.app/Ariadne', assert_app_alive(FakeCommands(), '1234'))

    def test_invalid_screenshot_is_failure(self):
        with tempfile.TemporaryDirectory() as temp:
            with self.assertRaisesRegex(RuntimeError, "PNG"):
                launch_and_capture(FakeCommands(image=False), "test-iphone", Path(temp), Path(temp) / "shot.png", sleep=lambda _: None)

    def test_validate_actual_bundle_and_executable_not_just_app_directory(self):
        with tempfile.TemporaryDirectory() as temp:
            app = Path(temp)
            with (app / "Info.plist").open("wb") as file:
                plistlib.dump({"CFBundleIdentifier": BUNDLE, "CFBundleExecutable": "Ariadne"}, file)
            with self.assertRaisesRegex(RuntimeError, "executable"):
                validate_app(app)
            (app / "Ariadne").write_bytes(b"test fixture")
            validate_app(app)
            with (app / "Info.plist").open("wb") as file:
                plistlib.dump({"CFBundleIdentifier": "some.other.app"}, file)
            with self.assertRaisesRegex(RuntimeError, "different app"):
                validate_app(app)

    def test_crash_reports_include_simulator_local_files_before_device_deletion(self):
        with tempfile.TemporaryDirectory() as temp:
            home = Path(temp)
            output = home / 'output'
            output.mkdir()
            reports = home / 'Library/Developer/CoreSimulator/Devices/udid/data/Library/Logs/CrashReporter'
            reports.mkdir(parents=True)
            (reports / 'Ariadne-new.ips').write_text('new app crash')
            (reports / 'OtherApp.ips').write_text('not ours')
            old = reports / 'Ariadne-old.ips'
            old.write_text('old app crash')
            os.utime(old, (0, 0))
            copy_crash_reports(output, 1, 'udid', home=home)
            self.assertEqual([p.name for p in (output / 'crashes').iterdir()], ['Ariadne-new.ips'])
            summary = crash_summary('{"app_name":"Ariadne"}\n{"exception":{"type":"EXC_CRASH"},"faultingThread":0,"threads":[{"frames":[{"symbol":"fatalError"}]}]}')
            self.assertIn('EXC_CRASH', summary)
            self.assertIn('fatalError', summary)

    def test_ci_failure_annotation_exposes_stage_without_artifact_download(self):
        with tempfile.TemporaryDirectory() as temp, patch("ios_verify.platform.system", return_value="Linux"), \
                patch.dict("os.environ", {"GITHUB_ACTIONS": "true"}):
            output = Path(temp)
            stream = io.StringIO()
            with contextlib.redirect_stdout(stream):
                self.assertEqual(verify(output / "absent.app", output), 1)
            annotation = stream.getvalue()
            self.assertIn("::error::iOS preflight:", annotation)
            self.assertIn("%0A", annotation)
            self.assertEqual(len(annotation.splitlines()), 1)
            self.assertFalse((output / "ios-first-launch.png").exists())

    def test_linux_fails_and_records_evidence_instead_of_reusing_old_screenshot(self):
        with tempfile.TemporaryDirectory() as temp, patch("ios_verify.platform.system", return_value="Linux"):
            output = Path(temp)
            (output / "ios-first-launch.png").write_bytes(png())
            self.assertEqual(verify(output / "absent.app", output), 1)
            self.assertFalse((output / "ios-first-launch.png").exists())
            result = json.loads((output / "result.json").read_text())
            self.assertEqual(result["status"], "failed")
            self.assertEqual(result["stage"], "preflight")
            self.assertTrue((output / "simulator.log").exists())


if __name__ == "__main__":
    unittest.main()
