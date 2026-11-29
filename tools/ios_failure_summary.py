#!/usr/bin/env python3
"""Expose real crash causes through Checks when artifact downloads are blocked."""
import json
import sys
from pathlib import Path


def crash_summary(text):
    decoder = json.JSONDecoder()
    objects = []
    remaining = text.lstrip()
    try:
        while remaining:
            value, end = decoder.raw_decode(remaining)
            if isinstance(value, dict):
                objects.append(value)
            remaining = remaining[end:].lstrip()
    except ValueError:
        return text[:3500]  # older plain-text .crash format
    if not objects:
        return text[:3500]
    report = objects[-1]
    fields = {key: report[key] for key in ('procName', 'exception', 'termination', 'asi', 'lastExceptionBacktrace') if key in report}
    threads = report.get('threads', [])
    fault = report.get('faultingThread')
    if isinstance(fault, int) and 0 <= fault < len(threads):
        fields['faultingFrames'] = threads[fault].get('frames', [])[:12]
    return json.dumps(fields or report, ensure_ascii=False)[:3500]


def emit(name, text):
    value = (name + ':\n' + text).replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A')
    print('::error::' + value)


def main():
    root = Path(sys.argv[1])
    result = root / 'result.json'
    if result.exists():
        emit('iOS verification result', result.read_text()[:3500])
    log = root / 'app.log'
    if log.exists():
        lines = log.read_text(errors='replace').splitlines()
        selected = [line for line in lines if any(word in line.lower() for word in ('exception', 'fatal', 'crash', 'abort', 'failed', 'error'))]
        emit('iOS app log', '\n'.join(selected or lines[-12:])[-3500:])
    for name in ('launch-stdout.log', 'launch-stderr.log', 'termination.log'):
        path = root / name
        if path.exists():
            lines = path.read_text(errors='replace').splitlines()
            if name == 'termination.log':
                selected = [line for line in lines if any(word in line.lower() for word in
                    ('terminate', 'exit', 'watchdog', 'jetsam', 'killed', 'exception', 'failed', 'crash'))]
                lines = selected or lines[-12:]
            if lines:
                emit(name, '\n'.join(lines)[-3500:])
    for report in sorted((root / 'crashes').glob('*'))[:4]:
        emit(report.name, crash_summary(report.read_text(errors='replace')))


if __name__ == '__main__':
    main()
