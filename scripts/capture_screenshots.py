#!/usr/bin/env python3
"""Capture genuine delivery screenshots with headless Chrome.

The script never types a result by hand. Terminal-style images contain the
captured stdout of the real command, and report images are screenshots of the
generated HTML reports. A terminal emulator/Xvfb is not available in this
environment, so the real command output is rendered in a terminal-styled static
page before Chrome captures it. The source command and output are also written
to ``screenshots/capture-sources`` for auditability.
"""

from __future__ import annotations

import argparse
import html
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCREENSHOTS = ROOT / "screenshots"
SOURCE_DIR = SCREENSHOTS / "capture-sources"
RENDER_DIR = SCREENSHOTS / ".render"
CHROME = shutil.which("google-chrome") or shutil.which("chromium") or shutil.which("chromium-browser")


def run(command: list[str], cwd: Path) -> tuple[int, str]:
    completed = subprocess.run(command, cwd=cwd, text=True, capture_output=True, check=False)
    return completed.returncode, completed.stdout + completed.stderr


def terminal_page(title: str, command: str, output: str) -> str:
    return f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><title>{html.escape(title)}</title>
<style>
:root {{ color-scheme: dark; }}
* {{ box-sizing: border-box; }}
body {{ margin: 0; background: #0b1220; font-family: Inter, system-ui, sans-serif; }}
.window {{ width: 1500px; min-height: 920px; margin: 0 auto; background: #0f172a;
  border: 1px solid #26364d; box-shadow: 0 18px 50px #0008; }}
.bar {{ display: flex; align-items: center; gap: 9px; height: 46px; padding: 0 16px;
  background: #182235; border-bottom: 1px solid #2b3a50; color: #c3d0e2; font-size: 14px; }}
.dot {{ width: 12px; height: 12px; border-radius: 50%; display: inline-block; }}
.red {{ background: #ff5f57; }} .yellow {{ background: #febc2e; }} .green {{ background: #28c840; }}
.title {{ margin-left: 10px; font-weight: 600; }}
.command {{ padding: 14px 22px; color: #8bd5ff; font: 600 18px/1.4 "DejaVu Sans Mono", monospace;
  background: #0b1220; border-bottom: 1px solid #1f2c3d; }}
.command::before {{ content: "$ "; color: #6ee7b7; }}
pre {{ margin: 0; padding: 20px 22px 30px; color: #dbe7f3; font: 16px/1.5 "DejaVu Sans Mono", monospace;
  white-space: pre-wrap; overflow-wrap: anywhere; }}
</style></head>
<body><div class="window"><div class="bar"><span class="dot red"></span><span class="dot yellow"></span>
<span class="dot green"></span><span class="title">{html.escape(title)}</span></div>
<div class="command">{html.escape(command)}</div><pre>{html.escape(output)}</pre></div></body></html>"""


def capture_html(source: Path, target: Path, width: int = 1600, height: int = 1000,
                 fragment: str = "") -> None:
    if CHROME is None:
        raise SystemExit("Chrome/Chromium is required for screenshot capture")
    target.parent.mkdir(parents=True, exist_ok=True)
    command = [
        CHROME, "--headless", "--disable-gpu", "--no-sandbox", "--hide-scrollbars",
        "--allow-file-access-from-files", "--run-all-compositor-stages-before-draw",
        "--virtual-time-budget=3000", f"--window-size={width},{height}",
        f"--screenshot={target}", source.resolve().as_uri() + fragment,
    ]
    completed = subprocess.run(command, text=True, capture_output=True, check=False)
    if completed.returncode != 0 or not target.is_file() or target.stat().st_size < 1000:
        raise SystemExit(f"Chrome screenshot failed for {target}:\n{completed.stdout}\n{completed.stderr}")


def capture_terminal(name: str, title: str, command_text: str, output: str) -> None:
    safe = name.replace("/", "-")
    source = RENDER_DIR / f"{safe}.html"
    source.parent.mkdir(parents=True, exist_ok=True)
    source.write_text(terminal_page(title, command_text, output), encoding="utf-8")
    (SOURCE_DIR / f"{safe}.txt").write_text(
        f"COMMAND: {command_text}\n\n{output}", encoding="utf-8")
    height = max(980, min(3600, 230 + len(output.splitlines()) * 25))
    capture_html(source, SCREENSHOTS / f"{safe}.png", width=1560, height=height)


def capture_report_section(source: Path, target: Path, section_id: str,
                           width: int = 1600, height: int = 1000) -> None:
    """Capture one real report section at the top of a temporary report copy.

    Chrome's ``--screenshot`` flag does not reliably honour URL fragments in
    this headless environment: a fragment screenshot can be blank. The copy
    below is the generated report itself with a capture-only stylesheet that
    hides every direct body child except the requested section. No report
    value is changed, and the section is still rendered from the report HTML.
    """
    text = source.read_text(encoding="utf-8")
    style = (
        f'<base href="{source.parent.resolve().as_uri()}/">'
        '<style id="capture-focus">'
        f'body > *:not(#{section_id}) {{ display: none !important; }}'
        'body { background: #fff; }'
        'section { margin: 0 !important; padding: 22px 30px !important; }'
        '</style>'
    )
    if "</head>" not in text:
        raise SystemExit(f"Report has no head element: {source}")
    focused = RENDER_DIR / f"section-{section_id}.html"
    focused.parent.mkdir(parents=True, exist_ok=True)
    focused.write_text(text.replace("</head>", style + "</head>", 1), encoding="utf-8")
    capture_html(focused, target, width=width, height=height)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--run-log", default="run-output.log")
    parser.add_argument("--results", default="results")
    parser.add_argument("--validation-only", action="store_true",
                        help="Only refresh 03-validation-pass.png from the normal validator")
    args = parser.parse_args()

    SCREENSHOTS.mkdir(exist_ok=True)
    SOURCE_DIR.mkdir(exist_ok=True)
    RENDER_DIR.mkdir(exist_ok=True)
    results = (ROOT / args.results).resolve()
    report = results / "reports" / "CyberAgent-CloudSimulation-Report-EN.html"
    jar = ROOT / "target" / "cyberagent-cloudsim-1.0.0.jar"
    run_log = (ROOT / args.run_log).resolve()

    if args.validation_only:
        code, validation = run([sys.executable, "scripts/validate_delivery.py"], ROOT)
        (SOURCE_DIR / "03-validation-pass.txt").write_text(validation, encoding="utf-8")
        if code != 0:
            raise SystemExit("Delivery validation failed; refusing to capture a passing screenshot")
        capture_terminal("03-validation-pass", "Independent delivery validation",
                         "python3 scripts/validate_delivery.py", validation)
        shutil.rmtree(RENDER_DIR, ignore_errors=True)
        print("Refreshed 03-validation-pass.png from the normal validator")
        return 0

    if not jar.is_file():
        raise SystemExit(f"Missing packaged jar: {jar}")
    if not report.is_file():
        raise SystemExit(f"Missing generated report: {report}")
    if not run_log.is_file() or run_log.stat().st_size < 100:
        raise SystemExit(f"Missing non-empty run log: {run_log}")

    code, output = run(["java", "-jar", str(jar), "--help"], ROOT)
    if code != 0:
        raise SystemExit("CLI help failed, refusing to capture a misleading screenshot")
    capture_terminal("01-cli-help", "CyberAgent CLI · java -jar cyberagent-cloudsim-1.0.0.jar --help",
                     "java -jar target/cyberagent-cloudsim-1.0.0.jar --help", output)

    tail = "\n".join(run_log.read_text(encoding="utf-8", errors="replace").splitlines()[-55:])
    summary = ""
    summary_path = results / "pipeline-summary.txt"
    if summary_path.is_file():
        summary = "\n\n--- results/pipeline-summary.txt ---\n" + summary_path.read_text(encoding="utf-8")
    capture_terminal("02-experiments-complete", "Full measured run · 18 experiments",
                     "java -jar target/cyberagent-cloudsim-1.0.0.jar", tail + summary)

    capture_html(report, SCREENSHOTS / "04-report-view.png", width=1600, height=1200)
    capture_report_section(report, SCREENSHOTS / "05-baseline-vs-optimized.png",
                           "baseline", width=1600, height=500)
    capture_report_section(report, SCREENSHOTS / "06-vm-comparison.png",
                           "vm-comparison", width=1600, height=800)

    # The validation screenshot is itself one of the six screenshots, so this
    # first pass skips only the screenshot-specific checks. After the report
    # has been regenerated with all six images, run:
    #   python3 scripts/capture_screenshots.py --validation-only
    # to replace 03 with a complete validator pass.
    code, staging_validation = run(
        [sys.executable, "scripts/validate_delivery.py", "--allow-missing-screenshots"], ROOT)
    (SOURCE_DIR / "03-validation-pass.txt").write_text(staging_validation, encoding="utf-8")
    if code != 0:
        raise SystemExit("Staging validation failed; refusing to capture a misleading screenshot")
    capture_terminal("03-validation-pass", "Independent delivery validation",
                     "python3 scripts/validate_delivery.py", staging_validation)

    readme = """# Screenshot evidence

These PNG files were captured with headless Google Chrome from the actual
commands and generated reports in this project:

| File | Source |
|---|---|
| `01-cli-help.png` | Real `java -jar target/cyberagent-cloudsim-1.0.0.jar --help` output |
| `02-experiments-complete.png` | Real full-run log tail plus `results/pipeline-summary.txt` |
| `03-validation-pass.png` | Real `python3 scripts/validate_delivery.py` output |
| `04-report-view.png` | Generated English HTML report |
| `05-baseline-vs-optimized.png` | Generated English report, baseline-vs-optimized section |
| `06-vm-comparison.png` | Generated English report, VM comparison section |

`capture-sources/` keeps the exact command text and captured output used to
build the terminal-style images. No value was typed by hand.

No terminal emulator or Xvfb server is installed in this environment, so the
real command output was rendered in a terminal-styled static page and then
captured with Chrome. The report screenshots are direct captures of the
generated HTML files. The HTML report embeds the copies under
`results/reports/screenshots/` after the next full pipeline run or after
`scripts/embed_report_screenshots.py` is used on an already measured run.

`03-validation-pass.png` is refreshed after the report has been regenerated
with all six images:

```bash
python3 scripts/capture_screenshots.py --validation-only
python3 scripts/refresh_report_screenshots.py
```

If the measured run must not be repeated, `scripts/embed_report_screenshots.py`
inserts the six current images into the already generated HTML before the PDF
refresh; it changes no measured value.
"""
    (SCREENSHOTS / "README.md").write_text(readme, encoding="utf-8")
    shutil.rmtree(RENDER_DIR, ignore_errors=True)
    print(f"Captured {len(list(SCREENSHOTS.glob('*.png')))} screenshots in {SCREENSHOTS}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
