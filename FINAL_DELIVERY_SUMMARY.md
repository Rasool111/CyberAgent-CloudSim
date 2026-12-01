# Final delivery summary

## Delivered

A complete, reproducible CyberAgent Technologies cloud simulation project at `CyberAgent-CloudSim`, built with Java 21, Maven and CloudSim Plus 8.0.0.

The project includes:

- 50-employee company model with 8 departments plus a separate Executive Management Office
- 14-node company network plus external Internet endpoint and 14 configured links
- One datacenter, 4 hosts, 12 VMs, 72 vCPUs and 187,904 MB VM RAM (~184 GB)
- Three scenarios: Normal 1,000, High 3,000 and Peak 5,000 cloudlets
- All 18 combinations of FirstFit/BestFit/WorstFit and TimeShared/SpaceShared
- Execution time, waiting time, CPU utilization, makespan, throughput, success rate and five-part cost analysis
- 54,000 measured cloudlet rows and all seven required CSVs
- 9 measured charts and 6 editable Draw.io diagrams with SVG/PNG previews
- English and Arabic RTL HTML and PDF reports
- SHA-256 artifact manifest and independent validation script
- 29 passing JUnit tests and complete delivery documentation

## Verification

Fresh verification on 2026-12-01:

- `mvn test`: 29 tests, 0 failures, 0 errors, 0 skipped, `BUILD SUCCESS`
- `mvn -q package`: exit 0, runnable shaded jar produced
- `python3 scripts/validate_delivery.py`: `PASS: 81 checks`
- PDF reports: English 18 pages, Arabic 19 pages, valid `%PDF-` headers
- Artifact manifest: valid JSON with SHA-256 hashes for 83 generated artifacts

See [docs/FINAL_VALIDATION_REPORT.md](docs/FINAL_VALIDATION_REPORT.md) for the full evidence table.

## Key measured results

| Scenario | Faster makespan scheduler | Makespan (s) | Throughput (/h) | Cost ($ for six experiments) |
|---|---|---:|---:|---:|
| Normal | TimeShared | 583.975500 | 6164.6422 | 169.349978295 |
| High | SpaceShared | 1728.014400 | 6249.9479 | 529.333066899 |
| Peak | SpaceShared | 3053.068000 | 5895.7088 | 890.751261150 |

All 54,000 cloudlets completed successfully. TimeShared reported zero pre-execution waiting; SpaceShared traded waiting for shorter start-to-finish durations. FirstFit and BestFit placed VMs identically for this ordering, and WorstFit's different spread did not change the measured performance. No artificial differences were introduced.

## Run it

```bash
cd CyberAgent-CloudSim
mvn -q clean test
mvn -q clean package
java -jar target/cyberagent-cloudsim-1.0.0.jar --config config --results results
python3 scripts/validate_delivery.py
```

Use `--no-pdf` if Google Chrome is unavailable.

## Honest constraints

- No CyberAgent-specific source PDF was available; the supplied master prompt is the authority. See `docs/REPORT_SOURCE_GAP.md`.
- Cost rates are illustrative USD model inputs, not provider prices.
- CloudSim Plus 8 VMs are not native `SimEntity` objects; VM-to-network-node mapping is explicit and documented.
- BRITE provides control-plane delays while CloudSim switch fabric handles datacenter traffic.

## Repository state

Branch: `feature/cyberagent-cloudsim-delivery`
Base branch for local integration: `main` (to be confirmed by the human partner before merge)
Final integration choice: pending per the development-branch workflow.
