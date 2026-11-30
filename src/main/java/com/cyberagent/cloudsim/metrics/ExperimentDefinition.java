package com.cyberagent.cloudsim.metrics;

import com.cyberagent.cloudsim.scheduling.AllocationPolicyType;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;

public record ExperimentDefinition(
        String scenarioId,
        String scenarioLabel,
        AllocationPolicyType allocationPolicy,
        SchedulingPolicyType schedulingPolicy) {

    public String experimentId() {
        return "EXP-" + scenarioId.toUpperCase()
                + "-" + allocationPolicy.code()
                + "-" + schedulingPolicy.code();
    }
}
