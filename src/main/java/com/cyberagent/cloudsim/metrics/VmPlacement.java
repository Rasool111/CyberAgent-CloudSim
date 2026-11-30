package com.cyberagent.cloudsim.metrics;

public record VmPlacement(
        String experimentId,
        String scenarioId,
        int vmId,
        String vmName,
        String vmRole,
        long hostId,
        int pes,
        long ramMb,
        double mips,
        String allocationPolicy,
        String schedulingPolicy) {
}
