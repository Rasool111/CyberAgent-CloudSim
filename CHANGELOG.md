# Changelog

All notable changes are recorded here. Dates use ISO format.

## [1.0.0] - 2026-12-01

### Added

- CyberAgent Technologies company model: 50 employees, 8 departments plus one Executive Management Office, slogan `Engineering the Digital Future.`
- Validated configuration loader for company, host, VM, network, scenario and cost inputs.
- BRITE-backed 14-node topology plus external Internet endpoint and 14 configured links.
- Deterministic workload generator using seed `20261130` and department task profiles.
- CloudSim Plus 8.0.0 experiment runner covering 3 scenarios x 3 allocation policies x 2 scheduling policies.
- Metrics for execution time, waiting time, CPU utilization, makespan, throughput and success rate.
- Explicit cost calculator for CPU, memory, storage, bandwidth and per-second platform time.
- Required CSV exporters: `normal-load.csv`, `high-load.csv`, `peak-load.csv`, `performance-comparison.csv`, `cost-comparison.csv`, `host-utilization.csv`, `vm-placement.csv`.
- Additional inventory, per-VM cost, per-experiment and topology CSVs.
- Nine JFreeChart charts generated from measured experiment results.
- Six editable Draw.io diagrams with SVG and PNG previews.
- English and Arabic RTL HTML reports and Chrome-rendered PDF versions.
- SHA-256 artifact manifest and `scripts/validate_delivery.py` independent validator.
- 29 JUnit tests and final delivery documentation.

### Fixed

- Corrected shortest-path expectation for R1 to DB1 from 4.5 ms to the configured 4.0 ms.
- Corrected CSV test column indexing after the expanded 16-column cloudlet schema.

### Documentation

- Added project README, requirements matrix, architecture, measured results summary, roadmap, report source gap, final validation report and final delivery summary.

### Notes

- No performance differences were fabricated between allocation policies that produced identical placements.
- All cost rates remain illustrative and configurable.
