# Generated CSV results

All files in this directory are generated from actual CloudSim Plus 8.0.0 runs.
No rows are hand-written.

| File | Contents |
|---|---|
| normal-load.csv | All cloudlet rows for the six normal-load experiments |
| high-load.csv | All cloudlet rows for the six high-load experiments |
| peak-load.csv | All cloudlet rows for the six peak-load experiments |
| all-cloudlet-results.csv | Every cloudlet row across all 18 experiments |
| performance-comparison.csv | One summary row per experiment |
| cost-comparison.csv | Cost breakdown and cost per cloudlet |
| cost-per-vm.csv | Cost attributed to each VM in each experiment |
| host-utilization.csv | CPU, RAM, bandwidth and PE utilization per host |
| vm-placement.csv | VM-to-host placement by experiment |
| workload-distribution.csv | Department/task counts and MI per scenario |
| baseline-vs-optimized.csv | Fixed baseline versus measured best per scenario |
| vm-configuration-comparison.csv | 12-VM measured costs, reservation cost/hour and rankings |
| network-topology.csv | Validated 14-node topology and link values |
| host-inventory.csv / vm-inventory.csv | Physical and virtual resource inventory |
| departments.csv / employees.csv | Company model |
| experiments/<ID>/cloudlets.csv | Per-experiment result file |
| experiments/<ID>/run.log | Per-experiment measured summary |

Cost rates are illustrative and configurable in `config/application.properties`.
They are not claimed to be a cloud provider's published prices.
Per-cloudlet `Cost` is direct CPU (total MI) plus bandwidth and is labelled
`CostSemantics=DIRECT_CPU_BANDWIDTH_USD`; memory, storage and platform are
reported at VM level in `cost-per-vm.csv` and are never double counted.
