#!/usr/bin/env python3
"""JUnit helpers for scripts/regression.sh.

  regression_report.py failed <junit.xml>
  regression_report.py summary <junit.xml> [rerun.xml ...]
"""
import sys
import xml.etree.ElementTree as ET


def _cases(path):
    """Yield (flow file, passed) for every testcase in a Maestro JUnit file."""
    for tc in ET.parse(path).getroot().iter("testcase"):
        name = tc.get("name", "")
        flow = tc.get("file") or f".maestro/{name}.yaml"
        bad = tc.find("failure") is not None or tc.find("error") is not None
        yield flow, not bad and tc.get("status", "SUCCESS") not in ("ERROR", "FAILURE")


def failed(path):
    return [flow for flow, ok in _cases(path) if not ok]


def summary(path, reruns=()):
    again = {}
    for r in reruns:
        again.update(_cases(r))
    rows = ["| flow | first run | re-run | result |", "|---|---|---|---|"]
    for flow, ok in _cases(path):
        if ok:
            first, rerun, result = "PASS", "-", "PASS"
        elif flow not in again:
            first, rerun, result = "FAIL", "-", "FAIL"
        elif again[flow]:
            first, rerun, result = "FAIL", "PASS", "FLAKY"
        else:
            first, rerun, result = "FAIL", "FAIL", "FAIL"
        rows.append(f"| {flow} | {first} | {rerun} | {result} |")
    return "\n".join(rows)


if __name__ == "__main__":
    if len(sys.argv) >= 3 and sys.argv[1] == "failed":
        for flow in failed(sys.argv[2]):
            print(flow)
    elif len(sys.argv) >= 3 and sys.argv[1] == "summary":
        print(summary(sys.argv[2], sys.argv[3:]))
    else:
        sys.exit("usage: regression_report.py failed <junit.xml> | summary <junit.xml> [rerun.xml ...]")
