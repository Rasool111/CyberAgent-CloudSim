package com.cyberagent.cloudsim.metrics;

public record HostUtilization(
        String experimentId,
        String scenarioId,
        long hostId,
        int vmCount,
        double cpuUtilizationPercent,
        double ramUtilizationPercent,
        double bandwidthUtilizationPercent,
        double peUtilizationPercent,
        double totalMips,
        double usedMips,
        String allocationPolicy,
        String schedulingPolicy) {
}
