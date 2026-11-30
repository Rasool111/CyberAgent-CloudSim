package com.cyberagent.cloudsim.metrics;

public record CloudletResult(
        String experimentId,
        String scenarioId,
        long cloudletId,
        long vmId,
        long hostId,
        String departmentId,
        String taskType,
        double startTime,
        double finishTime,
        double executionTime,
        double waitingTime,
        double cost,
        String status,
        String allocationPolicy,
        String schedulingPolicy,
        double cpuUtilizationPercent) {
}
