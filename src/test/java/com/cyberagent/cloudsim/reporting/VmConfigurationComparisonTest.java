package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import com.cyberagent.cloudsim.config.VmConfig;
import com.cyberagent.cloudsim.cost.CostBreakdown;
import com.cyberagent.cloudsim.cost.VmCost;
import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import com.cyberagent.cloudsim.metrics.ExperimentMetrics;
import com.cyberagent.cloudsim.metrics.CloudletResult;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.scheduling.AllocationPolicyType;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;
import com.cyberagent.cloudsim.util.CsvUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VmConfigurationComparisonTest {
    @TempDir
    Path tempDir;

    @Test
    void aggregatesMeasuredVmCostsAndRanksTheTwelveConfigurations() throws Exception {
        final AppConfig config = ConfigLoader.loadDefault();
        final List<ExperimentResult> results = new ArrayList<>();
        for (int index = 0; index < 2; index++) {
            final AllocationPolicyType allocation = index == 0
                    ? AllocationPolicyType.FIRST_FIT : AllocationPolicyType.BEST_FIT;
            final ExperimentDefinition definition = new ExperimentDefinition(
                    "normal", "normal", allocation, SchedulingPolicyType.TIME_SHARED);
            final ExperimentMetrics metrics = new ExperimentMetrics(
                    definition.experimentId(), "normal", allocation.label(), "TimeShared",
                    120, 120, 0, 100.0, 100, 1.2, 4320, 60, 0.5, 12, 0.1, 30, 50, 78, 0.65,
                    0, 0, 20);
            final Map<Integer, VmCost> costs = new LinkedHashMap<>();
            final List<CloudletResult> cloudlets = new ArrayList<>();
            for (VmConfig vm : config.vms()) {
                costs.put(vm.vmId(), new VmCost(vm.vmId(), vm.name(), vm.role(), 0, 10,
                        vm.vmId(), 0, 0, 0, 0, vm.vmId()));
                for (int task = 0; task < 10; task++) {
                    cloudlets.add(new CloudletResult(definition.experimentId(), "normal",
                            vm.vmId() * 100L + task, vm.vmId(), 0, "D02", "Synthetic",
                            0, 10 + task, 10 + task, 1 + task, 0.1, "SUCCESS",
                            allocation.label(), "TimeShared", 50));
                }
            }
            results.add(new ExperimentResult(definition, metrics,
                    new CostBreakdown(78, 0, 0, 0, 0), costs, cloudlets, List.of(), List.of()));
        }

        final VmConfigurationComparison comparison = VmConfigurationComparison.from(config, results);
        assertEquals(12, comparison.rows().size());
        assertEquals(1, comparison.bestMeasuredValue().vmId());
        final VmConfigurationComparison.VmComparisonRow first = comparison.rows().get(0);
        assertEquals(2, first.experiments());
        assertEquals(20, first.measuredCloudlets());
        assertEquals(2.0, first.measuredTotalUsd(), 1e-9);
        assertEquals(0.1, first.averageMeasuredCostPerCloudletUsd(), 1e-9);
        assertEquals(14.5, first.averageExecutionSeconds(), 1e-9);
        assertEquals(5.5, first.averageWaitingSeconds(), 1e-9);
        assertEquals(10.0, first.measuredCloudletsPerUsd(), 1e-9);
        final VmConfig vm = config.vms().get(0);
        final double expectedReservation = vm.totalMips() * config.costRates().cpuPerMi() * 3600
                + vm.ramMb() * config.costRates().memoryPerMbSecond() * 3600
                + (vm.storageMb() / 1024.0) * config.costRates().storagePerGbHour()
                + config.costRates().vmPlatformPerSecond() * 3600;
        assertEquals(expectedReservation, first.reservationCostPerHourUsd(), 1e-9);
        assertTrue(first.reservationCostRank() >= 1 && first.reservationCostRank() <= 12);

        final Path csv = tempDir.resolve("vm-configuration-comparison.csv");
        comparison.writeCsv(csv);
        final List<List<String>> rows = CsvUtils.read(csv);
        assertEquals(13, rows.size());
        assertEquals("VMId", rows.get(0).get(0));
        assertEquals("MeasuredValueRank", rows.get(0).get(20));
        assertEquals("AverageExecutionSeconds", rows.get(0).get(21));
        assertEquals("AverageWaitingSeconds", rows.get(0).get(22));
        assertEquals("MeasuredCloudletsPerUSD", rows.get(0).get(23));
    }
}
