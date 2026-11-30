package com.cyberagent.cloudsim.workloads;

import com.cyberagent.cloudsim.config.AppConfig;

import java.util.Map;

public final class WorkloadScenarios {
    private final Map<String, WorkloadScenario> scenarios;

    public WorkloadScenarios(final AppConfig config) {
        this.scenarios = new CloudletGenerator(config).generateAll();
    }

    public Map<String, WorkloadScenario> all() {
        return scenarios;
    }

    public WorkloadScenario get(final String id) {
        final WorkloadScenario scenario = scenarios.get(id);
        if (scenario == null) {
            throw new IllegalArgumentException("Unknown scenario: " + id);
        }
        return scenario;
    }
}
