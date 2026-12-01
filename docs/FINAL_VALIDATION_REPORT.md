# Final validation report

Date: 2026-12-01
Project: `CyberAgent-CloudSim`
Branch: `feature/cyberagent-cloudsim-delivery`
Scope: source, configuration, tests, generated simulation artifacts and delivery documentation.

## Commands and fresh outputs

| Check | Command | Fresh result |
|---|---|---|
| Unit and integration tests | `mvn test` | `Tests run: 29, Failures: 0, Errors: 0, Skipped: 0`; `BUILD SUCCESS`; 4.098 s; finished `2026-12-01T15:56:22+03:00`. Evidence: `evidence/mvn-test.log` |
| Packaging | `mvn -q package` | Exit 0; produced `target/cyberagent-cloudsim-1.0.0.jar` (7.0 MB). Evidence: `evidence/mvn-package.log` |
| Independent artifact validation | `python3 scripts/validate_delivery.py` | `PASS: 81 checks`. Evidence: `evidence/validate-delivery.log` |
| CLI smoke check | `java -jar target/cyberagent-cloudsim-1.0.0.jar --help` | Usage printed with all supported options. Evidence: `evidence/cli-help.log` |

The full artifact-generation run was executed earlier in this session with:

```bash
java -jar target/cyberagent-cloudsim-1.0.0.jar --config config --results results
```

Its console output is preserved in `run-output.log`, and its outputs are independently re-validated by the fresh artifact check above.

## Artifact checks

| Requirement | Evidence | Result |
|---|---|---|
| 18 experiments | `results/performance-comparison.csv` contains 18 data rows and 18 unique experiment IDs | Pass |
| 54,000 cloudlet rows | `results/all-cloudlet-results.csv` contains 54,001 lines including header | Pass |
| Scenario row counts | Normal 6,001; High 18,001; Peak 30,001 lines including headers | Pass |
| Required cloudlet fields | First eight columns are `CloudletId, VMId, HostId, StartTime, FinishTime, ExecutionTime, Cost, Status` | Pass |
| All cloudlets successful | 54,000 `SUCCESS` rows, 0 failures | Pass |
| Comparison CSVs | `performance-comparison.csv` and `cost-comparison.csv` each have 19 lines including header | Pass |
| Host utilization | `host-utilization.csv` has 73 lines = header + 18 x 4 hosts | Pass |
| VM placement | `vm-placement.csv` has 217 lines = header + 18 x 12 VMs | Pass |
| Charts | 9 PNG files, all valid and at least 1200x700 | Pass |
| Diagrams | 6 editable Draw.io XML files, 6 SVGs, 6 PNG previews | Pass |
| English report | HTML and 18-page PDF with all 18 experiment IDs | Pass |
| Arabic report | RTL Arabic HTML and 19-page PDF; Arabic title text extracted with `pdftotext` | Pass |
| PDF headers | Both PDFs begin with `%PDF-` | Pass |
| Manifest | Valid JSON; records 18 experiments, 54,000 rows, 0 failures, 9 charts, 6 diagrams, PDF rendered, SHA-256 hashes | Pass |
| Invalid numbers | No `NaN` or `Infinity` in reports or CSVs | Pass |
| Company model | 8 departments + 1 executive office = 50 employees | Pass |
| Network model | 14 nodes + Internet, 14 links, configured delays validated | Pass |
| Infrastructure model | 4 hosts, 12 VMs, 72 vCPUs, 187,904 MB VM RAM | Pass |
| Cost model | Five configured components; no `Cloudlet.getCost()` double counting | Pass |

## Measured run fingerprint

- Seed: `20261130`
- CloudSim Plus: `8.0.0`
- Scenario totals: 1,000 / 3,000 / 5,000 cloudlets per experiment
- Total completed cloudlets: 54,000
- Total illustrative cost across all experiments: $1,589.434306344
- Broker network delay: 24.5 ms from the configured BRITE path
- SHA-256 hashes: `results/artifact-manifest.json`

## Review of honesty constraints

- No CyberAgent-specific PDF was available; this is recorded in `docs/REPORT_SOURCE_GAP.md`.
- No result row, chart value or diagram placement was hand-written from assumptions.
- Cost rates are explicitly labeled illustrative and configurable.
- FirstFit/BestFit identical placements and unchanged WorstFit performance are reported without invented differences.
- CloudSim Plus 8 VM/network mapping limitations are disclosed in `docs/ARCHITECTURE.md`.

## Known limitations

- Application network traffic uses the CloudSim switch fabric; BRITE supplies control-plane path delay only.
- CloudSim Plus 8 VMs are not `SimEntity` objects; server-node mapping is explicit and validated, not native.
- PDF generation depends on local Google Chrome; `--no-pdf` is available.
- Cost rates are static and illustrative, not time-varying provider prices.

## Verdict

All fresh verification commands passed. The repository contains the source, configuration, tests, reproducible generated results and delivery documentation. Integration of the branch remains a decision for the human partner.
