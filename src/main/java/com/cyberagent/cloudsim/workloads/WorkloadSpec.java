package com.cyberagent.cloudsim.workloads;

/** Immutable deterministic description of one logical company request. */
public record WorkloadSpec(
        long id,
        String scenarioId,
        String departmentId,
        String taskType,
        long lengthMi,
        int pes,
        long inputMb,
        long outputMb,
        String targetRole,
        int activeUser,
        double arrivalTime) {
}
