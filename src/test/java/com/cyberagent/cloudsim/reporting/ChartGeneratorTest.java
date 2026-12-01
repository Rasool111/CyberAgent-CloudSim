package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.cost.CostBreakdown;
import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import com.cyberagent.cloudsim.metrics.ExperimentMetrics;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.metrics.HostUtilization;
import com.cyberagent.cloudsim.metrics.VmPlacement;
import com.cyberagent.cloudsim.scheduling.AllocationPolicyType;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartGeneratorTest {
    @TempDir
    Path tempDir;

    @Test
    void writesNinePngChartsFromExperimentResults() throws Exception {
        final List<ExperimentResult> results = sampleResults();

        final List<Path> charts = new ChartGenerator().generateAll(results, tempDir);

        assertEquals(9, charts.size());
        for (Path chart : charts) {
            assertTrue(Files.isRegularFile(chart), () -> "Missing chart: " + chart);
            assertTrue(Files.size(chart) > 5_000, () -> "Chart is too small to be real: " + chart);
            final BufferedImage image = ImageIO.read(chart.toFile());
            assertTrue(image != null && image.getWidth() >= 1200 && image.getHeight() >= 700,
                    () -> "Invalid chart image: " + chart);
        }
    }

    @Test
    void refusesToInventChartsWithoutResults() {
        assertThrows(IllegalArgumentException.class,
                () -> new ChartGenerator().generateAll(List.of(), tempDir));
    }

    private static List<ExperimentResult> sampleResults() {
        final List<ExperimentResult> results = new ArrayList<>();
        int index = 0;
        for (String scenario : List.of("normal", "high", "peak")) {
            for (AllocationPolicyType allocation : AllocationPolicyType.values()) {
                for (SchedulingPolicyType scheduling : SchedulingPolicyType.values()) {
                    index++;
                    results.add(sampleResult(scenario, allocation, scheduling, index));
                }
            }
        }
        return results;
    }

    private static ExperimentResult sampleResult(
            final String scenario,
            final AllocationPolicyType allocation,
            final SchedulingPolicyType scheduling,
            final int index) {
        final ExperimentDefinition definition = new ExperimentDefinition(scenario, scenario, allocation, scheduling);
        final ExperimentMetrics metrics = new ExperimentMetrics(
                definition.experimentId(), scenario, allocation.label(), scheduling.label(),
                1000 + index, 990 + index, 10, 99.0 - index * 0.1,
                100 + index * 2.0, 0.8, 2880, 90_000 + index * 100.0,
                90.0 + index, 12_000.0, 12.0, 30.0 + index,
                60.0 + index, 2.0 + index * 0.02, 0.002 + index * 0.00001,
                5000, 1200, 20.5);
        final CostBreakdown cost = new CostBreakdown(
                1.0 + index * 0.1, 0.4, 0.2, 0.1, 0.3);
        final List<VmPlacement> placements = new ArrayList<>();
        final List<HostUtilization> hosts = new ArrayList<>();
        for (int host = 0; host < 4; host++) {
            placements.add(new VmPlacement(definition.experimentId(), scenario, host + 1, "VM " + (host + 1),
                    "ROLE", host, 4, 8192, 40000, allocation.label(), scheduling.label()));
            hosts.add(new HostUtilization(definition.experimentId(), scenario, host, 3,
                    50.0 + host + index, 40.0 + host, 10.0 + host, 25.0 + host,
                    320_000, 100_000 + index * 100.0, allocation.label(), scheduling.label()));
        }
        return new ExperimentResult(definition, metrics, cost, new LinkedHashMap<>(), List.of(),
                placements, hosts);
    }

    @SuppressWarnings("unused")
    private static Map<String, Double> unusedMap() {
        return Map.of();
    }
}
