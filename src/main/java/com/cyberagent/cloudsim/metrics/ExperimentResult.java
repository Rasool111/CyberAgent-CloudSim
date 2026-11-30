package com.cyberagent.cloudsim.metrics;

import com.cyberagent.cloudsim.cost.CostBreakdown;
import com.cyberagent.cloudsim.cost.VmCost;

import java.util.List;
import java.util.Map;

public record ExperimentResult(
        ExperimentDefinition definition,
        ExperimentMetrics metrics,
        CostBreakdown costBreakdown,
        Map<Integer, VmCost> vmCosts,
        List<CloudletResult> cloudlets,
        List<VmPlacement> vmPlacements,
        List<HostUtilization> hostUtilizations) {
}
