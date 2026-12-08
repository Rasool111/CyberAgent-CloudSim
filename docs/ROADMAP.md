# Roadmap

## Delivered in v1.0.0

- Validated configuration model for company, hosts, 12 VMs, 14-node network and workload profiles.
- Deterministic workload generator with fixed seed `20261130`.
- Full 18-experiment CloudSim Plus 8.0.0 matrix.
- Per-cloudlet, comparison, cost, host-utilization, placement and inventory CSVs.
- 14 result charts generated from measured experiment objects.
- 9 editable Draw.io diagrams with SVG and PNG previews.
- English and Arabic RTL HTML and PDF reports.
- SHA-256 artifact manifest and independent validation script.
- 40 JUnit tests covering configuration, company, topology, workloads, cost, scheduling, simulation, CSV, charts, diagrams, reports, network SpaceShared behavior and pipeline behavior.

## Planned next steps

### 1. Network fidelity

- Map VM network effects to individual CloudSim network entities if the library version supports first-class VM endpoints.
- Replay every application packet through the BRITE topology instead of using BRITE for control-plane delays and the CloudSim switch fabric for measured request/response packets.
- Export per-link utilization from measured traffic.

Priority: High. This would remove the main documented network modeling limitation.

### 2. Elastic infrastructure

- Add auto-scaling policies that add or remove VMs during a run.
- Model host failures and VM migration.
- Compare static placement with dynamic consolidation.

Priority: Medium.

### 3. Cost realism

- Support time-varying regional CPU, memory, storage and egress tariffs.
- Add reserved versus on-demand pricing modes.
- Provide currency selection and localized number formatting while keeping USD as the auditable base.

Priority: Medium. Rates must remain configuration-driven and clearly labeled as illustrative unless a real price source is supplied.

### 4. Scheduling breadth

- Add priority, deadline and fair-share cloudlet schedulers.
- Add heterogeneous host types and compare energy-performance trade-offs.
- Include confidence intervals by running multiple deterministic seeds.

Priority: Medium.

### 5. Reporting and usability

- Add an interactive HTML dashboard with sortable experiment tables.
- Provide a single self-contained PDF appendix containing every per-cloudlet row.
- Add a CLI option to run a subset of experiments for faster development loops.

Priority: Low.

### 6. Continuous validation

- Run tests, full simulation and `scripts/validate_delivery.py` in CI.
- Publish artifact checksums with each release.
- Add schema validation for all generated CSV files.

Priority: High for multi-contributor use.

## Non-goals for v1.0.0

- No claim of provider pricing.
- No claim that CloudSim Plus 8 VMs are `SimEntity` objects.
- No fabricated experiment results or diagrams.
- No access to external or third-party systems; the work is a local simulation model.
