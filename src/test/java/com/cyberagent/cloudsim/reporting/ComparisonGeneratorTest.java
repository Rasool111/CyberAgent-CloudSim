package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.cost.CostBreakdown;
import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import com.cyberagent.cloudsim.metrics.ExperimentMetrics;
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

import static org.junit.jupiter.api.Assertions.assertEquals;

class ComparisonGeneratorTest {
    @TempDir
    Path tempDir;

    @Test
    void selectsMeasuredOptimumAndComputesDocumentedDeltas() throws Exception {
        final List<ExperimentResult> results = new ArrayList<>();
        results.add(result("normal", AllocationPolicyType.FIRST_FIT, SchedulingPolicyType.TIME_SHARED,
                100, 10, 5, 50, 1000));
        results.add(result("normal", AllocationPolicyType.BEST_FIT, SchedulingPolicyType.TIME_SHARED,
                80, 9, 4, 60, 1200));
        results.add(result("high", AllocationPolicyType.FIRST_FIT, SchedulingPolicyType.TIME_SHARED,
                200, 20, 10, 40, 500));
        results.add(result("high", AllocationPolicyType.WORST_FIT, SchedulingPolicyType.SPACE_SHARED,
                150, 22, 8, 45, 650));
        results.add(result("peak", AllocationPolicyType.FIRST_FIT, SchedulingPolicyType.TIME_SHARED,
                300, 30, 15, 30, 400));
        results.add(result("peak", AllocationPolicyType.BEST_FIT, SchedulingPolicyType.SPACE_SHARED,
                300, 29, 14, 31, 410));

        final ComparisonGenerator comparison = ComparisonGenerator.from(results);
        assertEquals(3, comparison.comparisons().size());

        final var normal = comparison.comparisons().get(0);
        assertEquals("EXP-NORMAL-FF-TS", normal.baselineExperimentId());
        assertEquals("EXP-NORMAL-BF-TS", normal.optimizedExperimentId());
        assertEquals(20.0, normal.makespanImprovementPercent(), 1e-9);
        assertEquals(10.0, normal.costImprovementPercent(), 1e-9);
        assertEquals(20.0, normal.p95WaitingImprovementPercent(), 1e-9);
        assertEquals(10.0, normal.cpuUtilizationChangePoints(), 1e-9);
        assertEquals(20.0, normal.throughputImprovementPercent(), 1e-9);

        final Path csv = tempDir.resolve("baseline-vs-optimized.csv");
        comparison.writeCsv(csv);
        final List<List<String>> rows = CsvUtils.read(csv);
        assertEquals(4, rows.size());
        assertEquals("Scenario", rows.get(0).get(0));
        assertEquals("normal", rows.get(1).get(0));
        assertEquals(ComparisonGenerator.OBJECTIVE, rows.get(1).get(20));
    }

    private static ExperimentResult result(
            final String scenario,
            final AllocationPolicyType allocation,
            final SchedulingPolicyType scheduling,
            final double makespan,
            final double cost,
            final double p95,
            final double cpu,
            final double throughput) {
        final ExperimentDefinition definition = new ExperimentDefinition(
                scenario, scenario, allocation, scheduling);
        final ExperimentMetrics metrics = new ExperimentMetrics(
                definition.experimentId(), scenario, allocation.label(), scheduling.label(),
                100, 100, 0, 100.0, makespan, throughput / 3600, throughput, 50, 0.5, 10, 0.1,
                p95, cpu, cost, cost / 100, 0, 0, 20.0);
        return new ExperimentResult(definition, metrics,
                new CostBreakdown(cost, 0, 0, 0, 0), new LinkedHashMap<>(), List.of(), List.of(), List.of());
    }
}
