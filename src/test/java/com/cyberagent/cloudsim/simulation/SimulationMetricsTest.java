package com.cyberagent.cloudsim.simulation;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import com.cyberagent.cloudsim.config.ScenarioConfig;
import com.cyberagent.cloudsim.metrics.CloudletResult;
import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.scheduling.AllocationPolicyType;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;
import com.cyberagent.cloudsim.workloads.CloudletGenerator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationMetricsTest {
    @Test
    void derivesEveryMetricAndCostFromMeasuredEvents() {
        final AppConfig config = ConfigLoader.loadDefault();
        final var scenario = new CloudletGenerator(config)
                .generate(new ScenarioConfig("normal", "Metrics", 25, 120));
        final ExperimentDefinition definition = new ExperimentDefinition(
                "normal", "Metrics", AllocationPolicyType.BEST_FIT, SchedulingPolicyType.SPACE_SHARED);

        final ExperimentResult result = new SimulationRunner(config).run(definition, scenario);
        final var metrics = result.metrics();
        final List<CloudletResult> cloudlets = result.cloudlets();

        assertEquals(120, metrics.totalCloudlets());
        assertEquals(120, result.cloudlets().size());
        assertTrue(result.cloudlets().stream().allMatch(c -> c.status().equals("SUCCESS")));
        assertEquals(120, metrics.completedCloudlets());
        assertEquals(0, metrics.failedCloudlets());
        assertEquals(100.0, metrics.successRatePercent(), 1e-9);

        final double maxFinish = cloudlets.stream().mapToDouble(CloudletResult::finishTime).max().orElseThrow();
        assertEquals(maxFinish, metrics.makespanSeconds(), 1e-9);
        assertEquals(120 / metrics.makespanSeconds(), metrics.throughputPerSecond(), 1e-9);
        assertEquals(metrics.throughputPerSecond() * 3600, metrics.throughputPerHour(), 1e-6);

        final double totalExecution = cloudlets.stream().mapToDouble(CloudletResult::executionTime).sum();
        final double totalWaiting = cloudlets.stream().mapToDouble(CloudletResult::waitingTime).sum();
        assertEquals(totalExecution, metrics.totalExecutionSeconds(), 1e-9);
        assertEquals(totalWaiting, metrics.totalWaitingSeconds(), 1e-9);
        assertEquals(totalExecution / 120, metrics.averageExecutionSeconds(), 1e-9);
        assertEquals(totalWaiting / 120, metrics.averageWaitingSeconds(), 1e-9);
        assertTrue(cloudlets.stream().allMatch(c -> c.waitingTime() >= 0));
        assertTrue(metrics.cpuUtilizationPercent() >= 0 && metrics.cpuUtilizationPercent() <= 100);
        assertTrue(metrics.makespanSeconds() > 0);
        assertTrue(metrics.brokerNetworkDelayMs() > 0);

        assertEquals(12, result.vmPlacements().size());
        assertTrue(result.vmPlacements().stream().allMatch(p -> p.hostId() >= 0));
        assertTrue(result.vmPlacements().stream().allMatch(p -> p.pes() > 0 && p.ramMb() > 0));
        assertEquals(4, result.hostUtilizations().size());
        assertTrue(result.hostUtilizations().stream().allMatch(h -> h.cpuUtilizationPercent() <= 100));
        assertTrue(result.hostUtilizations().stream().allMatch(h -> h.ramUtilizationPercent() <= 100));

        final double vmCostSum = result.vmCosts().values().stream().mapToDouble(c -> c.totalCost()).sum();
        assertEquals(vmCostSum, result.costBreakdown().total(), 1e-9);
        assertEquals(vmCostSum, metrics.totalCostUsd(), 1e-9);
        assertEquals(metrics.totalCostUsd() / 120, metrics.costPerCloudletUsd(), 1e-9);
        final double componentSum = result.costBreakdown().cpuCost() + result.costBreakdown().memoryCost()
                + result.costBreakdown().storageCost() + result.costBreakdown().bandwidthCost()
                + result.costBreakdown().platformCost();
        assertEquals(result.costBreakdown().total(), componentSum, 1e-9);
        final double directCost = cloudlets.stream().mapToDouble(CloudletResult::cost).sum();
        assertTrue(metrics.totalCostUsd() > directCost, "infrastructure reservations must be included");
        assertFalse(Double.isNaN(metrics.totalCostUsd()));
        assertFalse(Double.isInfinite(metrics.totalCostUsd()));
    }
}
