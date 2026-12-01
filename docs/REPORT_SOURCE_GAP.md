# Source document gap

## Finding

No CyberAgent-specific PDF source document was available in the workspace at the time of modeling. The supplied master prompt is therefore the authoritative source for company facts, network values, infrastructure profile, scenarios, policies, metrics, cost categories and deliverables.

## Impact

The reports and diagrams use only values traceable to:

- `config/application.properties`
- `config/departments.csv`
- `config/network-nodes.csv`
- `config/network-links.csv`
- `config/vms.csv`
- `config/workload-profiles.csv`
- measured CloudSim Plus 8.0.0 outputs in `results/`

No outside company history, financial figures, customer data, pricing or organizational claims were invented.

## Resolved ambiguities

| Ambiguity | Ruling | Evidence |
|---|---|---|
| “8 departments” versus 9 headcount rows totaling 50 | Model 8 rows typed `DEPARTMENT` plus 1 separate `EXECUTIVE_OFFICE`; all 9 rows total 50 employees | `config/departments.csv` |
| “184 GB VM RAM” | Configured exact RAM is 187,904 MB = 183.5 GiB, rounded to ~184 GB | `config/vms.csv` |
| Network nodes versus VMs | 14 logical company nodes plus an external Internet endpoint; 8 server nodes map to the 12 CloudSim VMs by validated role mapping | `config/network-nodes.csv` |
| Cloudlet cost in CloudSim | Use the project cost calculator only; `Cloudlet.getCost()` is deliberately not used to avoid double counting | `CostCalculator.java` |

## Verification status

Documented. If an authoritative CyberAgent PDF is supplied later, configuration values should be diffed against it, any changes re-run through the full pipeline, and `docs/REQUIREMENTS_MATRIX.md` updated with the new evidence.
