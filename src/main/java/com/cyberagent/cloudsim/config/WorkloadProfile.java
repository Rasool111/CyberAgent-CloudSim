package com.cyberagent.cloudsim.config;

import java.util.Arrays;
import java.util.List;

public record WorkloadProfile(
        String departmentId,
        String taskType,
        long minMi,
        long maxMi,
        int pes,
        long inputMb,
        long outputMb,
        List<String> targetRoles,
        int weight) {

    public static WorkloadProfile fromCsvRow(final List<String> row) {
        if (row.size() != 9) {
            throw new ConfigException("workload-profiles.csv row must contain 9 columns, got " + row.size());
        }
        return new WorkloadProfile(
                row.get(0),
                row.get(1),
                Long.parseLong(row.get(2)),
                Long.parseLong(row.get(3)),
                Integer.parseInt(row.get(4)),
                Long.parseLong(row.get(5)),
                Long.parseLong(row.get(6)),
                Arrays.stream(row.get(7).split("\\|")).map(String::trim).filter(s -> !s.isEmpty()).toList(),
                Integer.parseInt(row.get(8)));
    }
}
