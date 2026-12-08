# ☁️ CyberAgent CloudSim — Cloud Infrastructure & Network Simulation Platform

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Maven-3.9.12-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white" alt="Maven" />
  <img src="https://img.shields.io/badge/CloudSim_Plus-8.0.0-1F4E79?style=for-the-badge" alt="CloudSim Plus 8.0.0" />
  <img src="https://img.shields.io/badge/JFreeChart-1.5.4-2E75B6?style=for-the-badge" alt="JFreeChart 1.5.4" />
  <img src="https://img.shields.io/badge/JUnit-5-25A162?style=for-the-badge&logo=junit5&logoColor=white" alt="JUnit 5" />
  <img src="https://img.shields.io/badge/License-MIT-blue?style=for-the-badge" alt="MIT License" />
</p>

**CyberAgent CloudSim** is a reproducible, end-to-end cloud datacenter and enterprise network simulation platform built with **Java 21**, **Maven**, **CloudSim Plus 8.0.0**, and **JFreeChart**.

Modeling **CyberAgent Technologies** (*"Engineering the Digital Future."*), the simulator represents a 50-employee organization across 8 delivery departments and an Executive Management Office, a 14-node two-plane enterprise network, 1 datacenter with 4 physical hosts and 12 specialized VMs (72 vCPUs, ~184 GB RAM), and an exhaustive **18-experiment** scheduling matrix (**54,000** measured `NetworkCloudlet` executions) with automated CSV analytics, charts, editable Draw.io diagrams, and bilingual English/Arabic RTL reports.

> All performance and cost figures in `results/` are produced directly by measured CloudSim Plus 8.0.0 runs with deterministic seed `20261130`. Cost rates are illustrative, configurable USD model inputs—not published prices from a cloud provider.

---

## ✨ Key Features

- **🏢 Enterprise Organization & Deterministic Workloads**
  - Models 50 employees across 8 delivery departments plus 1 Executive Management Office (`D01`).
  - Generates reproducible workloads (`seed = 20261130`) across **Normal** (50 users / 1,000 cloudlets), **High** (150 users / 3,000 cloudlets), and **Peak** (250 users / 5,000 cloudlets) scenarios.

- **🌐 Two-Plane Enterprise Network (BRITE + Switch Fabric)**
  - **Control Plane:** `BriteNetworkTopology` modeling all 14 company logical nodes (`R1`, `FW1`, `SW-Core`, `SW-DMZ`, `SW-LAN`, `LB1`, `WEB1–2`, `API1–2`, `DB1–2`, `ST1`, `MON1`) plus the external `Internet` endpoint (`44.0 ms` broker-to-datacenter path delay).
  - **Data Plane:** CloudSim Plus `RootSwitch`, `AggregateSwitch`, and `EdgeSwitch` fabric carrying paired `NetworkCloudlet` request/response traffic with link bandwidth and switching latency derived from `config/network-links.csv`.

- **⚙️ Exhaustive 18-Experiment Scheduling Matrix**
  - Evaluates all combinations of **3 VM Allocation Policies** (`FirstFit`, `BestFit`, `WorstFit`) × **2 Cloudlet Schedulers** (`TimeShared`, `SpaceShared`) × **3 Load Scenarios**.
  - Achieves **100.00% completion** (54,000 / 54,000 cloudlets, 0 failures) with full per-cloudlet, per-VM, and per-host metrics.

- **💰 Five-Component Cost & Total-MI Utilization Model**
  - Computes explicit costs for **CPU** (using total MI = `length × PEs`), **Memory**, **Storage**, **Bandwidth**, and **VM Platform Time**—deliberately avoiding `Cloudlet.getCost()` double counting.

- **📊 Baseline vs. Optimized & 12-VM Rankings**
  - Compares the fixed baseline (`FirstFit + TimeShared`) against the measured optimum per scenario under a deterministic objective (`min makespan → min cost → min P95 waiting`).
  - Evaluates all 12 VM configurations by both hourly reservation cost and measured value (`MeasuredCloudletsPerUSD`).

- **📐 Bilingual Reporting, Editable Diagrams & Verification**
  - Produces **14 JFreeChart PNGs**, **9 editable Draw.io diagrams** (`.drawio`, `.svg`, `.png`), **6 execution/report screenshots**, **English + Arabic RTL HTML/PDF reports**, a **SHA-256 artifact manifest**, and an automated **122-check** Python validator.

---

## 🏗️ Architecture

```mermaid
graph TD
    Config["config/*.csv & application.properties"] -->|Validated by ConfigLoader| Company["Company & WorkloadGenerator (Seed 20261130)"]
    Config -->|14 Nodes & 14 Links| Topology["NetworkTopologyBuilder (BRITE Control Plane + Switch Fabric)"]
    Company -->|Normal 1k / High 3k / Peak 5k| Workload["NetworkWorkloadBuilder (Paired NetworkCloudlets)"]
    Topology --> Runner["SimulationRunner & ExperimentRunner (18 Experiments)"]
    Workload --> Runner
    Runner -->|CloudSim Plus 8.0.0 Events| Metrics["MetricsCalculator & CostCalculator (Total MI)"]
    Metrics --> Pipeline["ArtifactPipeline"]
    Pipeline --> CSV["Summary & Comparison CSVs"]
    Pipeline --> Charts["14 JFreeChart PNGs"]
    Pipeline --> Diagrams["9 Draw.io Diagrams (.drawio / .svg / .png)"]
    Pipeline --> Reports["Bilingual EN & AR RTL HTML / PDF Reports"]
    Pipeline --> Manifest["SHA-256 artifact-manifest.json"]
    Manifest --> Validator["scripts/validate_delivery.py (122 Checks)"]
```

---

## 📁 Project Structure

```text
CyberAgent-CloudSim/
├── config/                                # Authoritative company, host, VM, network, workload & cost configs
│   ├── application.properties             # Company metadata, seed, host specs, scenario sizes & cost rates
│   ├── departments.csv                    # 8 delivery departments + 1 Executive Management Office (50 staff)
│   ├── network-nodes.csv                  # 14 logical network nodes & security zones
│   ├── network-links.csv                  # 14 directed/bridged links with bandwidth (Mbps) & delay (ms)
│   ├── vms.csv                            # 12 specialized VMs (72 vCPUs, 187,904 MB RAM)
│   └── workload-profiles.csv              # Department task profiles, MI ranges & payload sizes
├── src/
│   ├── main/java/com/cyberagent/cloudsim/
│   │   ├── company/                       # Company, Department & Employee domain models
│   │   ├── config/                        # Strict ConfigLoader & configuration validation gates
│   │   ├── cost/                          # Five-component CostCalculator & CostRates
│   │   ├── datacenter/                    # HostFactory, VmFactory & VmCatalog
│   │   ├── metrics/                       # MetricsCalculator, host utilization & VM placement records
│   │   ├── network/                       # Two-plane BRITE topology, switch fabric & NetworkWorkloadBuilder
│   │   ├── reporting/                     # ArtifactPipeline, CsvExporter, ChartGenerator, DiagramGenerator, HTML/PDF
│   │   ├── scheduling/                    # FirstFit / BestFit / WorstFit & TimeShared / SpaceShared factories
│   │   ├── simulation/                    # SimulationRunner & ExperimentRunner (18-run matrix)
│   │   ├── util/                          # Deterministic CSV writer utilities
│   │   └── workloads/                     # Deterministic CloudletGenerator & WorkloadScenarios
│   └── test/java/com/cyberagent/cloudsim/ # 40 JUnit 5 unit & end-to-end integration tests
├── results/
│   ├── charts/                            # 14 measured JFreeChart PNG visualizations
│   ├── diagrams/                          # 9 editable Draw.io (.drawio) + SVG/PNG architecture diagrams
│   ├── *.csv                              # Summary, comparison, inventory, placement & utilization CSVs
│   ├── artifact-manifest.json             # SHA-256 manifest of generated deliverables
│   └── pipeline-summary.txt               # Run summary metadata
├── screenshots/                           # 6 genuine CLI, validation & report captures (+ capture-sources/)
├── scripts/
│   ├── validate_delivery.py               # Independent 122-check delivery validator
│   ├── capture_screenshots.py             # Headless Chrome screenshot pipeline
│   └── generate_project_guide.py          # Complete project guide PDF generator
├── docs/                                  # Architecture, results summary, requirements matrix, validation & roadmap
├── FINAL_DELIVERY_SUMMARY.md              # Executive delivery summary & measured highlights
├── RUN_INSTRUCTIONS.txt                   # Arabic step-by-step build, run & validation guide
├── CHANGELOG.md                           # Release changelog
├── LICENSE                                # MIT License
├── pom.xml                                # Maven build (Java 21, CloudSim Plus 8.0.0, JFreeChart 1.5.4)
└── README.md                              # Project documentation
```

> **Note:** Heavy regenerated outputs (`target/`, `*.log`, `results/all-cloudlet-results.csv`, `results/*-load.csv`, `results/experiments/`, `results/reports/`, and generated guide PDFs) are excluded via `.gitignore` and reproduced locally when you run the simulator.

---

## 📊 Measured Results & Visual Evidence

### Baseline vs. Optimized Highlights

| Scenario | Cloudlets | Baseline (`FF + TS`) Makespan | Optimized Configuration | Optimized Makespan | Makespan Gain | Six-Experiment Cost (USD) |
|---|---:|---:|---|---:|---:|---:|
| **Normal** | 1,000 | `510.426 s` | `EXP-NORMAL-WF-TS` (`WorstFit + TimeShared`) | `510.424 s` | `+0.0005%` | `$446.69` |
| **High** | 3,000 | `1,715.565 s` | `EXP-HIGH-FF-SS` (`FirstFit + SpaceShared`) | `1,653.060 s` | `+3.643%` | `$1,450.85` |
| **Peak** | 5,000 | `3,184.446 s` | `EXP-PEAK-FF-SS` (`FirstFit + SpaceShared`) | `2,979.476 s` | `+6.437%` | `$2,451.33` |

- **VM Configuration Rankings:** Lowest hourly reservation cost is **VM 1 / VM 2 (`Web Server 1/2`)** at `$72.1137/hr` (and **VM 2** achieves the best measured workload value at `59.98 cloudlets/USD`).
- **Total Measured Workload:** 18/18 experiments, **54,000/54,000** cloudlets succeeded (`0` failures), aggregate illustrative model cost **`$4,348.88`**.

### Architecture & Chart Previews

<p align="center">
  <img src="results/diagrams/network-two-plane.png" alt="Two-Plane Network Architecture" width="48%" />
  <img src="results/charts/makespan-by-policy.png" alt="Makespan by Policy" width="48%" />
</p>
<p align="center">
  <img src="results/charts/baseline-vs-optimized-makespan.png" alt="Baseline vs Optimized Makespan" width="48%" />
  <img src="screenshots/04-report-view.png" alt="Generated Report View" width="48%" />
</p>

---

## 🚀 Getting Started

### Prerequisites

- **Java 21** (JDK 21+)
- **Maven 3.9+**
- **Python 3.10+** (for `scripts/validate_delivery.py`, `capture_screenshots.py`, and `generate_project_guide.py`)
- *(Optional)* **Google Chrome / Chromium** for HTML-to-PDF report rendering (skip with `--no-pdf`)

### Build, Test & Run

```bash
# 1. Clone the repository
git clone https://github.com/Rasool111/CyberAgent-CloudSim.git
cd CyberAgent-CloudSim

# 2. Run the 40 JUnit 5 tests
mvn clean test

# 3. Package the runnable shaded JAR
mvn -q clean package

# 4. Run the full 18-experiment simulation & generate all CSVs, charts, diagrams & reports
java -jar target/cyberagent-cloudsim-1.0.0.jar --config config --results results
```

### CLI Options

```text
--config <dir>   Override the configuration directory (default: config)
--results <dir>  Override the output directory (default: results)
--no-pdf         Generate HTML reports without Chrome PDF rendering
--pdf            Render English and Arabic PDF reports (default)
--help, -h       Show CLI usage
```

Equivalent Maven run:

```bash
mvn -q exec:java
```

### Validate & Regenerate Optional Guides

```bash
# Run the independent delivery validator (122 checks after a full run)
python3 scripts/validate_delivery.py

# Regenerate the 25-page consolidated project guide PDF (requires Google Chrome)
python3 scripts/generate_project_guide.py
```

---

## ⚙️ Configuration & Cost Model Reference

All simulation inputs are defined in [`config/application.properties`](config/application.properties) and validated at startup by `ConfigLoader`:

| Parameter | Description | Configured Value |
|---|---|---|
| `simulation.seed` | Deterministic RNG seed for workload generation | `20261130` |
| `host.count` / `host.pes` | Physical datacenter hosts and PEs per host | `4` hosts × `32` PEs (`10,000` MIPS/PE) |
| `host.ramMb` / `host.storageMb` | RAM and storage per physical host | `131,072 MB` (128 GB) / `4,194,304 MB` (4 TB) |
| `scenario.*.cloudlets` | Requests generated per scenario | Normal `1,000` · High `3,000` · Peak `5,000` |
| `cost.cpuPerMi` | Illustrative CPU cost per total MI (`length × PEs`) | `$0.0000005` / MI |
| `cost.memoryPerMbSecond` | Memory reservation cost | `$0.0000000025` / MB·s |
| `cost.storagePerGbHour` | Storage reservation cost | `$0.00008` / GB·hr |
| `cost.bandwidthPerMb` | Network data transfer cost | `$0.000005` / MB |
| `cost.vmPlatformPerSecond` | VM platform uptime cost | `$0.00001` / VM·s |

---

## 📚 Documentation & Artifacts

- **[Architecture Guide](docs/ARCHITECTURE.md)** — Datacenter topology, two-plane networking, scheduling policies, and metric definitions
- **[Measured Results Summary](docs/RESULTS_SUMMARY.md)** — Full 18-experiment breakdown and cost analysis
- **[Requirements Matrix](docs/REQUIREMENTS_MATRIX.md)** — Requirement-to-implementation traceability table
- **[Final Validation Report](docs/FINAL_VALIDATION_REPORT.md)** — Verification commands, artifact checks, and constraints
- **[Final Delivery Summary](FINAL_DELIVERY_SUMMARY.md)** — Concise overview of all project deliverables
- **[Arabic Run Instructions (`RUN_INSTRUCTIONS.txt`)](RUN_INSTRUCTIONS.txt)** — دليل التشغيل والتحقق باللغة العربية
- **[Changelog](CHANGELOG.md)** — Version history and release notes

---

## 🔒 Reproducibility & Honest Constraints

- **Deterministic Seed & Strict Validation:** Every run uses seed `20261130`; `ConfigLoader` fails fast if organizational totals, node/link counts, or VM capacities drift.
- **Two-Plane Network Scope:** `BriteNetworkTopology` provides configured control-plane delays (`44.0 ms` broker-to-datacenter), while the CloudSim Plus switch fabric carries paired non-blocking `NetworkCloudlet` request/response traffic (chosen after TDD spikes showed blocking receives starve `SpaceShared` PEs). This is not a packet-perfect replay of a physical WAN.
- **Illustrative Pricing:** All monetary rates in `config/application.properties` are configurable simulation model parameters rather than commercial cloud quotes.

---

## 📄 License

This project is licensed under the [MIT License](LICENSE).
