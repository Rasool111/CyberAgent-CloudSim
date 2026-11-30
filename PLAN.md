# CyberAgent CloudSim Delivery Plan

Status: execution in progress. Every code task uses RED-GREEN-REFACTOR.

1. Baseline: compile the existing simulation core and record its smoke test.
2. Chart generation from measured experiment results.
3. Arabic and English HTML reports, plus Chrome PDF rendering.
4. Six editable Draw.io diagrams with SVG/PNG previews.
5. Executable application that runs all 18 experiments and writes every artifact.
6. Complete JUnit suite for configuration, company, topology, workload,
   scheduling, cost, metrics, CSV, charts, reports and diagrams.
7. Full pipeline run: clean build, tests, 18 experiments, charts, PDFs, diagrams.
8. Validation and delivery documentation, README, requirements matrix,
   architecture, roadmap, CHANGELOG and Git history.
9. Final review and delivery.

## Rulings

- The supplied master brief is the authoritative requirements source because no
  CyberAgent-specific project PDF existed in the workspace. Cost if wrong: a
  missing source document would need to be cross-checked later.
- Eight departments plus the Executive Management Office are modelled as nine
  organizational units totalling 50 employees. Cost if wrong: labels would need
  adjusting, not simulation data.
- CloudSim Plus 8 VMs are not `SimEntity` objects. Logical service nodes are
  mapped to real `SimEntity` topology endpoints while VM placement is recorded
  separately from the VM inventory. Cost if wrong: packet-level VM endpoints
  would need a different CloudSim integration.
