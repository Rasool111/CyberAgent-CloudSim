# Final validation report

Date: 2026-12-03
Project: `CyberAgent-CloudSim`
Branch: `feature/cyberagent-cloudsim-delivery`
Scope: source, configuration, tests, generated simulation artifacts, screenshots and delivery documentation.

## Commands and fresh outputs

| Check | Command | Fresh result |
|---|---|---|
| Unit and integration tests | `mvn test` | `Tests run: 40, Failures: 0, Errors: 0, Skipped: 0`; `BUILD SUCCESS` |
| Packaging | `mvn -DskipTests package` | Exit 0; produced `target/cyberagent-cloudsim-1.0.0.jar` |
| Full measured run | `java -jar target/cyberagent-cloudsim-1.0.0.jar --results results` | 18/18 experiments; 54,000/54,000 successful cloudlets; HTML and PDF reports generated |
| Independent artifact validation | `python3 scripts/validate_delivery.py` | `PASS: 122 checks` |
| Screenshot capture | `python3 scripts/capture_screenshots.py` | Six PNGs captured from real command output and generated reports (`screenshots/README.md`) |
| CLI smoke check | `java -jar target/cyberagent-cloudsim-1.0.0.jar --help` | Usage printed with all supported options |

## Artifact checks

| Requirement | Evidence | Result |
|---|---|---|
| 18 experiments | `results/performance-comparison.csv` contains 18 data rows and 18 unique experiment IDs | Pass |
| 54,000 cloudlet rows | `results/all-cloudlet-results.csv` contains 54,001 lines including header | Pass |
| Scenario row counts | Normal 6,001; High 18,001; Peak 30,001 lines including headers | Pass |
| Required cloudlet fields | First eight columns are `CloudletId, VMId, HostId, StartTime, FinishTime, ExecutionTime, Cost, Status`; `CostSemantics` is the 17th column | Pass |
| All cloudlets successful | 54,000 `SUCCESS` rows, 0 failures | Pass |
| Comparison CSVs | `performance-comparison.csv` and `cost-comparison.csv` each have 19 lines including header | Pass |
| Baseline vs optimized | `baseline-vs-optimized.csv` has one row per scenario and a documented selection objective | Pass |
| VM comparison | `vm-configuration-comparison.csv` has 12 VMs with measured cost, reservation cost, ranks, execution/waiting and cloudlets-per-USD | Pass |
| Host utilization | `host-utilization.csv` has 73 lines = header + 18 x 4 hosts | Pass |
| VM placement | `vm-placement.csv` has 217 lines = header + 18 x 12 VMs | Pass |
| Charts | 14 PNG files, all valid and at least 1200x700 | Pass |
| Diagrams | 9 editable Draw.io XML files, 9 SVGs, 9 PNG previews | Pass |
| Screenshots | 6 genuine PNG captures plus source README and capture-source records | Pass |
| English report | HTML and PDF with all 18 experiment IDs, baseline/VM/network/conclusion sections | Pass |
| Arabic report | RTL Arabic HTML and PDF with all required sections and Arabic conclusion | Pass |
| PDF headers | Both PDFs begin with `%PDF-` | Pass |
| Complete project guide | `python3 scripts/generate_project_guide.py` produced the 25-page `CyberAgent-CloudSim-Project-Guide.pdf` with an Arabic executive summary and English end-to-end technical sections | Pass |
| Manifest | Valid JSON; records 18 experiments, 54,000 rows, 0 failures, 14 charts, 9 diagrams, 6 screenshots, PDF rendered, SHA-256 hashes | Pass |
| Invalid numbers | No `NaN` or `Infinity` in reports or CSVs | Pass |
| Company model | 8 departments + 1 executive office = 50 employees; type/model/teams/services fields | Pass |
| Network model | 14 nodes + Internet, 14 links, configured delays, measured network activity table | Pass |
| Infrastructure model | 4 hosts, 12 VMs, 72 vCPUs, 187,904 MB VM RAM | Pass |
| Cost model | Five configured components; total MI for CPU; no `Cloudlet.getCost()` double counting | Pass |

## Measured run fingerprint

- Seed: `20261130`
- CloudSim Plus: `8.0.0`
- Scenario totals: 1,000 / 3,000 / 5,000 cloudlets per experiment
- Total completed cloudlets: 54,000
- Total illustrative cost across all experiments: $4,348.876353
- Broker network delay: 44.000000 ms from the configured BRITE path
- SHA-256 hashes: `results/artifact-manifest.json`

## Review of honesty constraints

- Project configuration and brief serve as the authoritative specification baseline.
- No result row, chart value or diagram placement was hand-written from assumptions.
- Cost rates are explicitly labeled illustrative and configurable.
- FirstFit/BestFit identical placements and WorstFit's actual measured differences are reported without invented differences.
- CloudSim Plus 8 VM/network mapping limitations are disclosed in `docs/ARCHITECTURE.md`.
- Screenshots are genuine captures. Because no terminal emulator or Xvfb is installed, real terminal output was rendered in a terminal-styled page and captured with headless Chrome; `screenshots/README.md` records the source command/output.

## Known limitations

- Application network traffic uses the CloudSim switch fabric; BRITE supplies control-plane path delay only.
- CloudSim Plus 8 VMs are not `SimEntity` objects; server-node mapping is explicit and validated, not native.
- Neither side consumes the peer packet; both request and response packets are still sent. This non-blocking model is required to avoid SpaceShared PE starvation and cross-VM circular waits.
- PDF generation depends on local Google Chrome; `--no-pdf` is available.
- Cost rates are static and illustrative, not time-varying provider prices.

## Verdict

All fresh verification commands passed. The repository contains the source, configuration, tests, reproducible generated results, screenshots and delivery documentation. Integration of the branch remains a decision for the human partner.
