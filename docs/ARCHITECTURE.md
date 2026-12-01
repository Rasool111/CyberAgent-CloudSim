# Architecture

## Purpose

This document describes how the CyberAgent CloudSim project turns validated configuration inputs into measured simulation artifacts. It is the implementation reference for the delivery in `CyberAgent-CloudSim`.

## System flow

```text
config/*.properties, *.csv
        |
        v
ConfigLoader (mandatory validation)
        |
        +--> CompanyModel (50 employees, 8 departments + executive office)
        +--> NetworkTopologyModel (14 nodes, 14 links, Internet endpoint)
        +--> WorkloadGenerator (deterministic seed 20261130)
        |
        v
ExperimentRunner (3 scenarios x 3 allocation policies x 2 schedulers)
        |
        v
SimulationRunner (one real CloudSim Plus 8.0.0 experiment)
        |
        v
ExperimentResult + List<CloudletResult>
        |
        +--> MetricsCalculator --> performance-comparison.csv, host-utilization.csv
        +--> CostCalculator ----> cost-comparison.csv, cost-per-vm.csv
        +--> CsvExporter -------> scenario, per-experiment and inventory CSVs
        +--> ChartGenerator ----> 9 measured PNG charts
        +--> DiagramGenerator --> 6 editable Draw.io files + previews
        +--> HtmlReportGenerator > English and Arabic RTL HTML
        +--> ChromePdfRenderer -> English and Arabic PDF
        |
        v
ArtifactPipeline --> artifact-manifest.json (SHA-256)
```

## Modules

### Configuration

`ConfigLoader` reads `config/application.properties` and the CSV files. It validates:

- 50 employees and 8 `DEPARTMENT` units plus 1 `EXECUTIVE_OFFICE`
- 4 hosts, 32 PEs per host, 10,000 MIPS per PE, 128 GB RAM, 4 TB storage, 10 Gbps
- 12 VMs totaling 72 vCPUs and 187,904 MB RAM
- 14 company network nodes plus 1 external Internet endpoint
- 14 required links with the configured bandwidth and delay values
- scenario sizes of 1,000 / 3,000 / 5,000 cloudlets
- positive cost rates

The 9 organizational rows resolve the conflict between “8 departments” and the 9-row headcount table: the eight delivery departments plus a separately typed Executive Management Office still total 50 employees.

### Company model

`CompanyModel` preserves each unit's name, type, employee count, duties, used services and workload profile. The department CSV and generated employee inventory are exported into `results/` so the report can be traced back to configuration.

### Network model

`NetworkTopologyModel` loads the 14 nodes and 14 links, validates node references and computes shortest-path delays.

`SimulationRunner` creates:

- one BRITE topology for the configured control-plane links; the Internet-to-R1 link contributes the configured 20 ms external ingress delay and the remaining links contribute the configured internal delays
- a switch fabric for datacenter internal networking
- `SimEntityNullBase` service endpoints for non-VM nodes: Internet, R1, FW1, SW-Core, SW-DMZ, SW-LAN and LB1
- mappings from server nodes WEB1, WEB2, API1, API2, DB1, DB2, ST1 and MON1 to the corresponding CloudSim VMs

CloudSim Plus 8 VMs are not `SimEntity` instances, so the server-node-to-VM relationship is represented by explicit validated mapping data rather than by attaching network entities to VMs. This is documented as a modeling limitation; it is not hidden.

### Workload generator

`WorkloadGenerator` uses `java.util.Random` with seed `20261130`. For each scenario it builds tasks from department workload profiles, assigns target VM roles, samples MI and data sizes within configured ranges, and ensures every configured task type appears. The generated count equals the scenario cloudlet count exactly.

### Simulation

`ExperimentRunner` executes every combination of:

- scenarios: Normal (50 users / 1,000 cloudlets), High (150 / 3,000), Peak (250 / 5,000)
- allocation policies: FirstFit, BestFit, WorstFit
- scheduling policies: TimeShared, SpaceShared

`SimulationRunner` creates the datacenter, broker, VMs and cloudlets, runs `CloudSim.start()`, and turns finished cloudlets into `CloudletResult` records. It records the VM-to-host placement and per-experiment measured run logs.

### Metrics

Metric definitions used in CSVs and reports:

| Metric | Definition |
|---|---|
| StartTime | Cloudlet execution start reported by CloudSim |
| FinishTime | Cloudlet completion time reported by CloudSim |
| ExecutionTime | `FinishTime - StartTime`; for TimeShared this includes wall-clock time spent sharing a PE |
| WaitingTime | CloudSim `getWaitingTime()`: time from submission to execution start |
| CPU utilization (experiment) | Total completed cloudlet MI divided by aggregate VM MIPS and makespan |
| Host CPU utilization | MIPS allocated to resident VMs divided by host MIPS capacity |
| Makespan | Maximum cloudlet finish time minus minimum submission time |
| Throughput | Completed cloudlets divided by makespan, reported per second and per hour |
| Success rate | Completed cloudlets divided by submitted cloudlets |

These definitions make TimeShared and SpaceShared comparable in wall-clock terms while preserving their different queueing behavior: TimeShared cloudlets start immediately and have zero measured waiting time; SpaceShared cloudlets wait for an available PE and then run with shorter start-to-finish durations.

### Cost model

`CostCalculator` uses the explicit configured rates:

```text
CPU cost       = total executed MI * cost.cpuPerMi
memory cost    = sum(VM RAM MB * VM lifetime seconds * cost.memoryPerMbSecond)
storage cost   = sum(VM storage GB * VM lifetime hours * cost.storagePerGbHour)
bandwidth cost = total transferred MB * cost.bandwidthPerMb
platform cost  = sum(VM lifetime seconds * cost.vmPlatformPerSecond)
total cost     = CPU + memory + storage + bandwidth + platform
```

`Cloudlet.getCost()` is deliberately not used. CloudSim characteristics are set to the same configured values for traceability, but the project's calculator is the single source of cost so that no component is counted twice.

The per-cloudlet `Cost` column contains only the directly attributable CPU and bandwidth portions. Shared memory, storage and platform costs are reported separately in `cost-comparison.csv` and `cost-per-vm.csv`.

Rates are illustrative USD model inputs and are not provider prices.

### Reporting

- `CsvExporter` writes all result and inventory CSVs; required cloudlet fields are `CloudletId`, `VMId`, `HostId`, `StartTime`, `FinishTime`, `ExecutionTime`, `Cost`, `Status`.
- `ChartGenerator` uses JFreeChart 1.5.4 and reads `ExperimentResult` objects. It rejects empty results.
- `DiagramGenerator` emits editable `.mxfile` Draw.io XML plus SVG and PNG previews. Placement diagrams use measured placements, not invented topology.
- `HtmlReportGenerator` emits English and Arabic RTL reports with all 18 experiment IDs, charts, diagrams, cost disclaimer, validation section and limitations.
- `ChromePdfRenderer` renders HTML to PDF with Google Chrome and validates the `%PDF-` header.
- `ArtifactPipeline` orchestrates the writers and records SHA-256 hashes in `artifact-manifest.json`.

### Validation layers

1. Configuration validation before simulation.
2. JUnit tests for config, company, topology, workloads, cost, scheduling factories, simulation metrics and CSV export.
3. Artifact pipeline tests for CSV, chart, diagram, HTML and PDF outputs.
4. `scripts/validate_delivery.py` for independent post-run checks of the generated delivery.

## Design decisions

- **Deterministic seed** makes the run reproducible.
- **Explicit cost calculator** avoids double counting with CloudSim internal cost fields.
- **Separate executive office** reconciles the 8-department requirement with the 9-row headcount table.
- **BRITE plus switch fabric** provides real configured link delays while keeping datacenter switching inside CloudSim.
- **Documented VM/network mapping** avoids claiming that CloudSim Plus 8 VMs are network entities.
- **No fabricated outputs** — charts, diagrams, tables and reports are derived from measured experiment objects or validated configuration.

## Known limitations

- VM-to-network-node mapping is representational; CloudSim Plus 8 VMs do not implement `SimEntity`.
- Control-plane delays are from BRITE; cloudlet network traffic uses CloudSim's internal switch model and does not replay every application packet.
- Cost rates are illustrative and static, not market quotes or time-varying tariffs.
- Allocation policies with identical placements produce identical performance values; no artificial differences are introduced.
- PDF rendering requires Google Chrome unless `--no-pdf` is used.
