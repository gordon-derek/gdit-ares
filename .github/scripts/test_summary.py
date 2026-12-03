"""Render Surefire XML reports as a short Markdown test summary.

Usage: python3 test_summary.py [reports_dir]   (default: target/surefire-reports)
"""

import glob
import sys
import xml.etree.ElementTree as ET

MARKER = "<!-- ci-test-summary -->"


def main() -> None:
    sys.stdout.reconfigure(encoding="utf-8")  # emoji on non-UTF-8 consoles (Windows)
    reports_dir = sys.argv[1] if len(sys.argv) > 1 else "target/surefire-reports"
    files = sorted(glob.glob(f"{reports_dir}/TEST-*.xml"))
    print(MARKER)
    print("### Test summary")
    if not files:
        print("No test reports found: the build failed before tests ran. See the job log.")
        return

    total = failed = errored = skipped = 0
    seconds = 0.0
    rows, failures = [], []
    for path in files:
        suite = ET.parse(path).getroot()
        t, f, e, s = (int(suite.get(k, 0)) for k in ("tests", "failures", "errors", "skipped"))
        secs = float(suite.get("time", 0))
        total, failed, errored, skipped = total + t, failed + f, errored + e, skipped + s
        seconds += secs
        name = suite.get("name", "?").rsplit(".", 1)[-1]
        icon = "❌" if f or e else "✅"
        rows.append(f"| {icon} `{name}` | {t - f - e - s} | {f + e} | {s} | {secs:.1f}s |")
        for case in suite.iter("testcase"):
            problem = case.find("failure")
            if problem is None:
                problem = case.find("error")
            if problem is not None:
                message = (problem.get("message") or problem.get("type") or "").splitlines()
                first = message[0][:200] if message else ""
                failures.append(f"- `{name}.{case.get('name')}`: {first}")

    passed = total - failed - errored - skipped
    status = "❌ failing" if failed or errored else "✅ passing"
    print(
        f"**{status}**: {passed} passed, {failed + errored} failed, {skipped} skipped "
        f"of {total} tests in {seconds:.1f}s"
    )
    print()
    print("| Class | Passed | Failed | Skipped | Time |")
    print("|---|---:|---:|---:|---:|")
    print("\n".join(rows))
    if failures:
        print()
        print("**Failures**")
        print("\n".join(failures))


if __name__ == "__main__":
    main()
