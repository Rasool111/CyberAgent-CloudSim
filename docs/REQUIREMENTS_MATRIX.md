# Requirements matrix

Status is **Met** unless an explicit documented exception or clarification is required. Evidence paths are relative to the project root.

| # | Requirement | Implementation | Evidence | Status |
|---|---|---|---|---|
| 1 | Company name CyberAgent Technologies | Configured company name used in app logs, reports and diagrams | `config/application.properties`; `results/reports/*.html` | Met |
| 2 | Slogan “Engineering the Digital Future.” | Configured and shown in English and Arabic reports | `config/application.properties`; `results/reports/*AR.html` | Met |
| 3 | 50 employees | Company model and employee inventory total 50 | `config/departments.csv`; `results/employees.csv` | Met |
| 4 | 8 departments | Eight rows typed `DEPARTMENT`; one separate `EXECUTIVE_OFFICE` makes the 9-row headcount table total 50 | `config/departments.csv`; `docs/ARCHITECTURE.md` | Met with documented clarification |
| 5 | Exactly 14 company logical nodes | Topology loader validates 14 nodes; external Internet is separate | `config/network-nodes.csv`; `results/network-topology.csv` | Met |
| 6 | External Internet endpoint | Configured as external endpoint and shown on topology diagram | `config/application.properties`; `config/network-links.csv` | Met |
| 7 | 14 required links with exact bandwidth/delay | Topology loader validates every configured value; BRITE path delay measured | `config/network-links.csv`; `results/network-topology.csv` | Met |
| 8 | One datacenter | Simulation runner creates one datacenter per experiment | `src/main/java/.../simulation/SimulationRunner.java` | Met |
| 9 | 4 hosts with 32 PEs, 10,000 MIPS, 128 GB RAM, 4 TB, 10 Gbps | Host profile configured and validated | `config/application.properties`; `results/host-inventory.csv` | Met |
| 10 | 12 VMs | VM inventory contains 12 roles | `config/vms.csv`; `results/vm-inventory.csv` | Met |
| 11 | 72 vCPUs | Sum of VM PEs is 72; loader validates | `config/vms.csv`; `scripts/validate_delivery.py` | Met |
| 12 | 184 GB VM RAM | 187,904 MB = 183.5 GiB, rounded to ~184 GB | `config/vms.csv`; `results/vm-inventory.csv` | Met with rounding noted |
| 13 | Normal: 50 users / 1,000 cloudlets | Configured and generated | `config/application.properties`; `results/normal-load.csv` | Met |
| 14 | High: 150 users / 3,000 cloudlets | Configured and generated | `config/application.properties`; `results/high-load.csv` | Met |
| 15 | Peak: 250 users / 5,000 cloudlets | Configured and generated | `config/application.properties`; `results/peak-load.csv` | Met |
| 16 | FirstFit, BestFit, WorstFit | Allocation policy factories and 3 policy labels | `src/main/java/.../scheduling/`; `results/vm-placement.csv` | Met |
| 17 | TimeShared and SpaceShared | CloudSim cloudlet schedulers wired by experiment ID | `src/main/java/.../scheduling/`; experiment IDs in `results/performance-comparison.csv` | Met |
| 18 | All 18 policy/scenario combinations | 3 scenarios x 3 allocations x 2 schedulers executed | `results/performance-comparison.csv` | Met |
| 19 | Execution and waiting time measured | Captured per cloudlet from CloudSim | `results/all-cloudlet-results.csv` | Met |
| 20 | CPU utilization, makespan, throughput, success rate measured | Aggregated per experiment | `results/performance-comparison.csv` | Met |
| 21 | Cost: CPU, memory, storage, bandwidth, platform per second | Explicit calculator; no `Cloudlet.getCost()` double counting | `src/main/java/.../cost/CostCalculator.java`; `results/cost-comparison.csv` | Met |
| 22 | Cost values presented as configurable illustrations | Disclaimer in README, reports and results README | `README.md`; `results/README.md`; `results/reports/*.html` | Met |
| 23 | Required cloudlet CSV fields | Exact first eight columns in all cloudlet CSVs | `results/all-cloudlet-results.csv`; `scripts/validate_delivery.py` | Met |
| 24 | Required output CSVs | All required CSVs exist with measured rows, including `baseline-vs-optimized.csv` and `vm-configuration-comparison.csv` | `results/*.csv`; `scripts/validate_delivery.py` | Met |
| 25 | Charts from real results | 14 PNGs generated from `ExperimentResult`; empty results rejected | `results/charts/`; `ChartGeneratorTest` | Met |
| 26 | Draw.io architecture/roadmap/network/placement diagrams | 9 editable `.drawio` diagrams plus SVG/PNG previews, including two-plane network, baseline-vs-optimized and VM comparison | `results/diagrams/` | Met |
| 27 | English report with 18 experiments | HTML + PDF report contains all IDs | `results/reports/*EN.*` | Met |
| 28 | Arabic report | RTL Arabic HTML + PDF with Arabic fonts and extracted Arabic text | `results/reports/*AR.*` | Met |
| 29 | Tests | 40 JUnit tests pass | `mvn test` output in `docs/FINAL_VALIDATION_REPORT.md` | Met |
| 30 | Reproducibility | Seed 20261130 and config validation | `config/application.properties`; `ConfigLoader` | Met |
| 31 | No fabricated results | Rows/charts/reports derived from simulation/config; validation script checks counts and screenshot provenance | `src/main/java/.../reporting/`; `scripts/validate_delivery.py`; `screenshots/README.md` | Met |
| 32 | CyberAgent source baseline | No external CyberAgent-specific PDF was supplied; the project configuration and brief serve as the authoritative baseline | `config/application.properties`; `docs/ARCHITECTURE.md` | Documented scope |
| 33 | Baseline versus optimized comparison | Fixed FirstFit+TimeShared baseline and measured best per scenario, with delta CSV, charts and report section | `results/baseline-vs-optimized.csv`; `ComparisonGenerator`; `results/reports/*.html` | Met |
| 34 | VM configuration comparison and cheapest VM | 12 measured VM configurations, reservation cost/hour, value ranks and explicit cheapest/reservation statement | `results/vm-configuration-comparison.csv`; `VmConfigurationComparison`; `results/reports/*.html` | Met |
| 35 | Company type, business model, teams and services | First-class configured fields plus 8 departments and executive office; shown in EN/AR reports | `config/application.properties`; `Company`; `results/departments.csv`; reports | Met |
| 36 | Result screenshots | Six genuine captures of CLI, completion, validation and report views, embedded in both reports | `screenshots/`; `results/reports/screenshots/` | Met |
| 37 | Final conclusion | English `15. Conclusion` and Arabic `15. الخلاصة` with measured findings and recommendations | `results/reports/*.html`; `results/reports/*.pdf` | Met |

## Notes

- VM RAM is 187,904 MB. The requirement's “184 GB” is treated as a rounded GiB figure; the exact configured value is preserved and used in all calculations.
- FirstFit and BestFit produced identical VM placements for this VM ordering. WorstFit produced a different spread; the actual measured makespan/cost differences are reported from the final CSVs rather than assumed. No artificial difference is claimed.
