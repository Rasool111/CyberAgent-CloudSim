# Screenshot evidence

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
