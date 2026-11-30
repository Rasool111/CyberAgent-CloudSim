package com.cyberagent.cloudsim.metrics;

public record ExperimentMetrics(
        String experimentId,
        String scenarioId,
        String allocationPolicy,
        String schedulingPolicy,
        int totalCloudlets,
        int completedCloudlets,
        int failedCloudlets,
        double successRatePercent,
        double makespanSeconds,
        double throughputPerSecond,
        double throughputPerHour,
        double totalExecutionSeconds,
        double averageExecutionSeconds,
        double totalWaitingSeconds,
        double averageWaitingSeconds,
        double p95WaitingSeconds,
        double cpuUtilizationPercent,
        double totalCostUsd,
        double costPerCloudletUsd,
        long totalInputMb,
        long totalOutputMb,
        double brokerNetworkDelayMs) {
}
