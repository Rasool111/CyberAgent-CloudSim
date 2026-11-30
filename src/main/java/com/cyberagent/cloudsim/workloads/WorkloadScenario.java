package com.cyberagent.cloudsim.workloads;

import com.cyberagent.cloudsim.config.ScenarioConfig;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public record WorkloadScenario(ScenarioConfig configuration, List<WorkloadSpec> requests) {

    public Map<String, Long> departmentDistribution() {
        return requests.stream().collect(Collectors.groupingBy(
                WorkloadSpec::departmentId,
                TreeMap::new,
                Collectors.counting()));
    }

    public Map<String, Long> taskDistribution() {
        return requests.stream().collect(Collectors.groupingBy(
                WorkloadSpec::taskType,
                TreeMap::new,
                Collectors.counting()));
    }

    public long totalMi() {
        return requests.stream().mapToLong(WorkloadSpec::lengthMi).sum();
    }

    public long totalInputMb() {
        return requests.stream().mapToLong(WorkloadSpec::inputMb).sum();
    }

    public long totalOutputMb() {
        return requests.stream().mapToLong(WorkloadSpec::outputMb).sum();
    }

    public double averageLengthMi() {
        return requests.stream().mapToLong(WorkloadSpec::lengthMi).average().orElse(0);
    }
}
