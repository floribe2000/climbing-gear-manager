#!/usr/bin/env python3
"""Lists failed tests as annotations on the pull request and in the summary of the job.

Reads the JUnit files of all modules, and the coverage report if there is one. Only the test task itself decides
whether the job fails.
"""

import glob
import os
import sys
import xml.etree.ElementTree as ElementTree

COVERAGE = "build/reports/kover/report.xml"
PATTERNS = ("**/build/test-results/**/*.xml", "**/build/outputs/androidTest-results/**/*.xml")


def escape(text: str) -> str:
    """Escapes text for a workflow command, so that a test message cannot start another command."""
    return text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def line_coverage() -> list[str]:
    if not os.path.exists(COVERAGE):
        return []
    for counter in ElementTree.parse(COVERAGE).getroot().findall("counter"):
        if counter.get("type") == "LINE":
            covered, missed = int(counter.get("covered")), int(counter.get("missed"))
            return ["", f"Line coverage: {100 * covered / max(covered + missed, 1):.1f} %"]
    return []


def main() -> None:
    title = sys.argv[1]
    total, failures = 0, []
    files = {file for pattern in PATTERNS for file in glob.glob(pattern, recursive=True)}
    for file in sorted(files):
        for case in ElementTree.parse(file).iter("testcase"):
            total += 1
            problem = case.find("failure") if case.find("failure") is not None else case.find("error")
            if problem is not None:
                name = f"{case.get('classname')} > {case.get('name')}"
                failures.append((name, problem.get("message") or (problem.text or "").strip()[:1000]))

    for name, message in failures:
        print(f"::error title={escape(title)}::{escape(name)}%0A{escape(message)}")

    lines = [f"### {title}: {total} tests, {len(failures)} failed", ""]
    lines += [f"- `{name.replace('`', '')}`" for name, _ in failures]
    lines += line_coverage()
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as output:
            output.write("\n".join(lines) + "\n")
    print("\n".join(lines))


main()
