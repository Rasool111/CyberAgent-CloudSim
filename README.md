# CyberAgent Technologies Cloud Infrastructure Simulation

A reproducible CloudSim Plus 8.0.0 model of CyberAgent Technologies' cloud infrastructure. The project models 50 employees across 8 departments plus a separate Executive Management Office, a 14-node company network plus the Internet, one datacenter with 4 hosts and 12 VMs, three load scenarios, and all 18 combinations of 3 VM allocation policies and 2 cloudlet scheduling policies.

The slogan used throughout the model and reports is **Engineering the Digital Future.**

> All performance and cost numbers in `results/` were produced by real CloudSim runs. Cost rates are illustrative, configurable USD model rates, not published prices from any cloud provider.

## Contents

| Path | Purpose |
|---|---|
| `config/` | Authoritative inputs: company units, host profile, 12 VMs, 14 nodes, 14 links, workload profiles, cost rates |
| `src/main/java/.../config/` | Configuration loading and mandatory validation |
| `src/main/java/.../company/` | Company and employee model |
| `src/main/java/.../network/` | BRITE-backed topology and network validation |
| `src/main/java/.../workloads/` | Deterministic workload generator |
| `src/main/java/.../simulation/` | Experiment matrix, CloudSim runner, metrics |
| `src/main/java/.../cost/` | Cost model |
| `src/main/java/.../reporting/` | CSV, charts, Draw.io diagrams, HTML/PDF reports, manifest pipeline |
| `src/test/java/` | JUnit 5 test suite |
| `results/` | Generated results, charts, diagrams, reports and SHA-256 manifest |
| `docs/` | Requirements matrix, architecture, results summary, roadmap and validation docs |
| `scripts/validate_delivery.py` | Independent artifact validation script |

## Verified environment

- Java 21
- Maven 3.9.12
- CloudSim Plus 8.0.0
- JFreeChart 1.5.4
- JUnit 5
- Google Chrome for HTML-to-PDF rendering; PDF generation can be skipped with `--no-pdf`

## Build, test and run

```bash
cd CyberAgent-CloudSim
mvn -q clean test
mvn -q clean package
java -jar target/cyberagent-cloudsim-1.0.0.jar \
  --config config \
  --results results
```

The CLI also accepts:

```text
--config <dir>   Override the configuration directory (default: config)
--results <dir>  Override the output directory (default: results)
--no-pdf         Skip PDF rendering
--pdf            Force PDF rendering when Chrome is available
--help, -h       Show usage
```

Equivalent Maven execution:

```bash
mvn -q exec:java
```

## What is measured

Each experiment records, from CloudSim events:

- cloudlet start and finish times
- execution time as `finish - start`
- waiting time before execution
- CPU utilization
- makespan
- throughput
- success rate
- cost breakdown

Definitions and limitations are documented in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/RESULTS_SUMMARY.md](docs/RESULTS_SUMMARY.md).

## Generated artifacts

A full run generates:

- `normal-load.csv`, `high-load.csv`, `peak-load.csv`, and `all-cloudlet-results.csv` — 54,000 measured cloudlet rows
- `performance-comparison.csv` and `cost-comparison.csv` — one row for each of the 18 experiments
- `host-utilization.csv`, `vm-placement.csv`, `cost-per-vm.csv`, inventory and topology CSVs
- 9 PNG charts derived from measured results
- 6 editable Draw.io diagrams with SVG and PNG previews
- English and Arabic RTL HTML reports plus PDF versions
- `artifact-manifest.json` with SHA-256 hashes

`results/README.md` indexes the generated CSV files.

## Validate the delivery

```bash
python3 scripts/validate_delivery.py
```

It checks experiment coverage, CSV row counts and headers, successful cloudlet status, chart and diagram validity, report contents, Arabic RTL markers, PDF headers, and manifest consistency.

## Reproducibility

Workload generation uses fixed seed `20261130` from `config/application.properties`. Configuration files are validation gates: the run fails if required counts or values are inconsistent. All generated rows come from simulation results; no result rows are hand-written.

## Key documents

- [Requirements matrix](docs/REQUIREMENTS_MATRIX.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Measured results summary](docs/RESULTS_SUMMARY.md)
- [Roadmap](docs/ROADMAP.md)
- [Report source gap](docs/REPORT_SOURCE_GAP.md)
- [Final validation report](docs/FINAL_VALIDATION_REPORT.md)
- [Final delivery summary](FINAL_DELIVERY_SUMMARY.md)
- [Changelog](CHANGELOG.md)
