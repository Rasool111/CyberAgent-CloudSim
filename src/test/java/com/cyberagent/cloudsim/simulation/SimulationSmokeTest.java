package com.cyberagent.cloudsim.simulation;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import com.cyberagent.cloudsim.config.ScenarioConfig;
import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.scheduling.AllocationPolicyType;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;
import com.cyberagent.cloudsim.workloads.CloudletGenerator;
import com.cyberagent.cloudsim.workloads.WorkloadScenario;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationSmokeTest {
    @Test
    void runsARealCloudSimExperiment() {
        final AppConfig config = ConfigLoader.loadDefault();
        final WorkloadScenario scenario = new CloudletGenerator(config)
                .generate(new ScenarioConfig("normal", "Smoke", 10, 80));
        final ExperimentDefinition definition = new ExperimentDefinition(
                "normal", "Smoke", AllocationPolicyType.FIRST_FIT, SchedulingPolicyType.TIME_SHARED);
        final ExperimentResult result = new SimulationRunner(config).run(definition, scenario);

        assertEquals(80, result.metrics().totalCloudlets());
        assertEquals(80, result.metrics().completedCloudlets());
        assertEquals(0, result.metrics().failedCloudlets());
        assertTrue(result.metrics().makespanSeconds() > 0);
        assertTrue(result.metrics().totalCostUsd() > 0);
        assertEquals(12, result.vmPlacements().size());
        assertTrue(result.vmPlacements().stream().allMatch(v -> v.hostId() >= 0));
        assertTrue(result.cloudlets().stream().allMatch(c -> c.status().equals("SUCCESS")));
    }
}
