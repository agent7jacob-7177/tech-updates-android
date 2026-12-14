import subprocess
import sys
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "regression_report.py"


def junit(**flows):
    cases = ""
    for name, ok in flows.items():
        n = name.replace("_", "-")
        body = "" if ok else "<failure>Unknown error</failure>"
        cases += f'<testcase id="{n}" name="{n}" classname="{n}" file=".maestro/{n}.yaml">{body}</testcase>'
    return f'<?xml version="1.0"?><testsuites><testsuite name="Test Suite">{cases}</testsuite></testsuites>'


def run(tmp_path, cmd, *docs):
    paths = []
    for i, d in enumerate(docs):
        p = tmp_path / f"{i}.xml"
        p.write_text(d)
        paths.append(str(p))
    out = subprocess.run([sys.executable, str(SCRIPT), cmd, *paths], capture_output=True, text=True, check=True)
    return out.stdout.splitlines()


def test_all_pass(tmp_path):
    doc = junit(r1_a=True, r2_b=True)
    assert run(tmp_path, "failed", doc) == []
    rows = run(tmp_path, "summary", doc)
    assert rows[2:] == ["| .maestro/r1-a.yaml | PASS | - | PASS |", "| .maestro/r2-b.yaml | PASS | - | PASS |"]


def test_one_fail(tmp_path):
    doc = junit(r1_a=True, r2_b=False)
    assert run(tmp_path, "failed", doc) == [".maestro/r2-b.yaml"]
    assert run(tmp_path, "summary", doc)[-1] == "| .maestro/r2-b.yaml | FAIL | - | FAIL |"
    rerun = junit(r2_b=False)
    assert run(tmp_path, "summary", doc, rerun)[-1] == "| .maestro/r2-b.yaml | FAIL | FAIL | FAIL |"


def test_flaky(tmp_path):
    doc = junit(r1_a=True, r2_b=False)
    rows = run(tmp_path, "summary", doc, junit(r2_b=True))
    assert rows[2:] == ["| .maestro/r1-a.yaml | PASS | - | PASS |", "| .maestro/r2-b.yaml | FAIL | PASS | FLAKY |"]
