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
- Fourteen JFreeChart charts generated from measured experiment results, including baseline-vs-optimized and VM comparison views.
- Nine editable Draw.io diagrams with SVG and PNG previews, including the two-plane network, baseline-vs-optimized and VM ranking views.
- Baseline-vs-optimized CSV, report section and comparison charts.
- Twelve-VM configuration comparison with measured cost, reservation cost, value ranks and cheapest-VM statement.
- Six genuine result screenshots embedded in both HTML/PDF reports, with capture-source records.
- English and Arabic RTL HTML reports and Chrome-rendered PDF versions with final conclusion.
- SHA-256 artifact manifest and `scripts/validate_delivery.py` independent validator.
- Complete project guide PDF with an Arabic executive summary and English end-to-end technical narrative.
- 40 JUnit tests and final delivery documentation.

### Fixed

- Corrected shortest-path expectation for R1 to DB1 from 4.5 ms to the configured 4.0 ms.
- Corrected CSV test column indexing after the expanded 16-column cloudlet schema.
- Corrected CPU cost and utilization to use total MI (`length x PEs`) and added explicit `CostSemantics`.
- Moved measured workload to real paired `NetworkCloudlet` request/response packets through the CloudSim switch fabric.
- Fixed SpaceShared PE starvation found by two network TDD spikes: both sides now use non-blocking send + execute tasks, so a late or missing packet cannot hold a PE or create a cross-VM circular wait.
- Disabled unused CloudSim host state history that accumulated millions of entries and caused an OOM in the final Peak SpaceShared run; added `HostFactoryTest`.
- Derived fabric bandwidth/delay from configured links instead of hard-coded literals.

### Documentation

- Added project README, requirements matrix, architecture, measured results summary, roadmap, report source gap, final validation report and final delivery summary.

### Notes

- No performance differences were fabricated between allocation policies that produced identical placements.
- All cost rates remain illustrative and configurable.
