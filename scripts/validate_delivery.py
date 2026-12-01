#!/usr/bin/env python3
"""Independent delivery validation for the generated CyberAgent artifacts."""

from __future__ import annotations

import csv
import json
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RESULTS = ROOT / "results"
EXPECTED_EXPERIMENTS = {
    f"EXP-{scenario}-{allocation}-{scheduling}"
    for scenario in ("NORMAL", "HIGH", "PEAK")
    for allocation in ("FF", "BF", "WF")
    for scheduling in ("TS", "SS")
}
REQUIRED_CLOUDLET_FIELDS = [
    "CloudletId", "VMId", "HostId", "StartTime", "FinishTime", "ExecutionTime", "Cost", "Status"
]
failures: list[str] = []
checks: list[str] = []


def check(condition: bool, message: str) -> None:
    if condition:
        checks.append(message)
    else:
        failures.append(message)


def rows(name: str) -> list[list[str]]:
    path = RESULTS / name
    check(path.is_file(), f"{name} exists")
    if not path.is_file():
        return []
    with path.open(encoding="utf-8", newline="") as handle:
        return list(csv.reader(handle))


def png_dimensions(path: Path) -> tuple[int, int] | None:
    if not path.is_file():
        return None
    with path.open("rb") as handle:
        header = handle.read(24)
    if len(header) < 24 or header[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return struct.unpack(">II", header[16:24])


for name, expected_rows in {
    "normal-load.csv": 6001,
    "high-load.csv": 18001,
    "peak-load.csv": 30001,
    "all-cloudlet-results.csv": 54001,
    "performance-comparison.csv": 19,
    "cost-comparison.csv": 19,
    "host-utilization.csv": 73,
    "vm-placement.csv": 217,
    "departments.csv": 10,
    "employees.csv": 51,
    "network-topology.csv": 15,
}.items():
    data = rows(name)
    check(len(data) == expected_rows, f"{name} has {expected_rows} lines (found {len(data)})")

cloudlets = rows("all-cloudlet-results.csv")
if cloudlets:
    check(cloudlets[0][:8] == REQUIRED_CLOUDLET_FIELDS, "cloudlet CSV has the required field names and order")
    check(len(cloudlets[0]) == 16, "cloudlet CSV has 16 columns")
    check(all(len(row) == 16 for row in cloudlets[1:]), "every cloudlet row has 16 columns")
    check(all(row[7] == "SUCCESS" for row in cloudlets[1:]), "every measured cloudlet succeeded")
    check(all(row[8] in EXPECTED_EXPERIMENTS for row in cloudlets[1:]), "all cloudlet rows reference valid experiments")
    check(all(float(row[6]) > 0 for row in cloudlets[1:]), "every cloudlet cost is positive")
    check(all(int(row[2]) >= 0 for row in cloudlets[1:]), "every cloudlet has a valid host id")

performance = rows("performance-comparison.csv")
if performance:
    experiments = {row[0] for row in performance[1:]}
    check(experiments == EXPECTED_EXPERIMENTS, "all 18 unique experiments are present")
    check(all(row[7] == "100.0000" for row in performance[1:]), "all experiments report 100% success")
    check(all(float(row[17]) > 0 for row in performance[1:]), "all experiments have positive cost")

charts = sorted((RESULTS / "charts").glob("*.png"))
check(len(charts) == 9, f"9 chart PNGs exist (found {len(charts)})")
check(all((dim := png_dimensions(chart)) and dim[0] >= 1200 and dim[1] >= 700 for chart in charts),
      "all charts are valid PNG images at report resolution")

diagram_names = [
    "company-organization", "network-topology", "datacenter-architecture",
    "vm-placement", "scheduling-workflow", "experiment-methodology",
]
for name in diagram_names:
    base = RESULTS / "diagrams" / name
    check(base.with_suffix(".drawio").is_file(), f"{name}.drawio exists")
    check(base.with_suffix(".svg").is_file(), f"{name}.svg exists")
    check((dims := png_dimensions(base.with_suffix(".png"))) is not None and dims[0] >= 800,
          f"{name}.png preview is valid")
    if base.with_suffix(".drawio").is_file():
        text = base.with_suffix(".drawio").read_text(encoding="utf-8")
        check("<mxfile" in text and "<mxGraphModel" in text, f"{name}.drawio is editable mxGraph XML")

for language in ("EN", "AR"):
    html = RESULTS / "reports" / f"CyberAgent-CloudSimulation-Report-{language}.html"
    pdf = RESULTS / "reports" / f"CyberAgent-CloudSimulation-Report-{language}.pdf"
    check(html.is_file(), f"{language} HTML report exists")
    check(pdf.is_file(), f"{language} PDF report exists")
    if html.is_file():
        text = html.read_text(encoding="utf-8")
        check(all(experiment in text for experiment in EXPECTED_EXPERIMENTS),
              f"{language} report includes all 18 experiment IDs")
        check("NaN" not in text and "Infinity" not in text, f"{language} report has no invalid numbers")
    if pdf.is_file():
        with pdf.open("rb") as handle:
            check(handle.read(5) == b"%PDF-", f"{language} PDF has a valid header")
arabic = RESULTS / "reports" / "CyberAgent-CloudSimulation-Report-AR.html"
if arabic.is_file():
    text = arabic.read_text(encoding="utf-8")
    check('dir="rtl"' in text and 'lang="ar"' in text, "Arabic report is RTL")
    check("تقرير محاكاة" in text, "Arabic report contains Arabic report title")

manifest_path = RESULTS / "artifact-manifest.json"
check(manifest_path.is_file(), "artifact manifest exists")
if manifest_path.is_file():
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    check(manifest.get("experiments") == 18, "manifest records 18 experiments")
    check(manifest.get("cloudletRows") == 54000, "manifest records 54,000 cloudlet rows")
    check(manifest.get("completedCloudlets") == 54000, "manifest records 54,000 completed cloudlets")
    check(manifest.get("failedCloudlets") == 0, "manifest records zero failures")
    check(manifest.get("charts") == 9 and manifest.get("diagrams") == 6, "manifest records 9 charts and 6 diagrams")
    check(manifest.get("pdfRendered") is True, "manifest records that PDFs were rendered")
    check(all(len(item["sha256"]) == 64 for item in manifest["artifacts"]), "all manifest hashes are SHA-256")

all_csv_text = "\n".join(
    path.read_text(encoding="utf-8", errors="replace")
    for path in RESULTS.glob("*.csv")
)
check("NaN" not in all_csv_text and "Infinity" not in all_csv_text, "no CSV contains NaN or Infinity")

print(f"PASS: {len(checks)} checks")
for failure in failures:
    print(f"FAIL: {failure}")
sys.exit(1 if failures else 0)
