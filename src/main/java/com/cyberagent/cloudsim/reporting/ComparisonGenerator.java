package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.util.CsvUtils;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Compares the fixed baseline configuration (FirstFit + TimeShared) with the
 * measured best configuration for each scenario. The selection objective is
 * documented and deterministic: minimum makespan, then minimum total cost,
 * then minimum P95 waiting time.
 */
public final class ComparisonGenerator {
    public record ScenarioComparison(
            String scenarioId,
            String baselineExperimentId,
            String optimizedExperimentId,
            String optimizedAllocationPolicy,
            String optimizedSchedulingPolicy,
            double baselineMakespanSeconds,
            double optimizedMakespanSeconds,
            double makespanImprovementPercent,
            double baselineCostUsd,
            double optimizedCostUsd,
            double costImprovementPercent,
            double baselineP95WaitingSeconds,
            double optimizedP95WaitingSeconds,
            double p95WaitingImprovementPercent,
            double baselineCpuUtilizationPercent,
            double optimizedCpuUtilizationPercent,
            double cpuUtilizationChangePoints,
            double baselineThroughputPerHour,
            double optimizedThroughputPerHour,
            double throughputImprovementPercent) {
    }

    public static final String OBJECTIVE =
            "minimum makespan, tie-break minimum total cost, then minimum P95 waiting time";

    private final List<ScenarioComparison> comparisons;

    private ComparisonGenerator(final List<ScenarioComparison> comparisons) {
        this.comparisons = List.copyOf(comparisons);
    }

    public static ComparisonGenerator from(final List<ExperimentResult> results) {
        if (results == null || results.isEmpty()) {
            throw new IllegalArgumentException("Comparison requires measured experiment results");
        }
        final List<ScenarioComparison> rows = new ArrayList<>();
        for (String scenario : List.of("normal", "high", "peak")) {
            final List<ExperimentResult> subset = results.stream()
                    .filter(result -> result.metrics().scenarioId().equals(scenario))
                    .toList();
            final ExperimentResult baseline = subset.stream()
                    .filter(result -> result.metrics().allocationPolicy().equalsIgnoreCase("FirstFit"))
                    .filter(result -> result.metrics().schedulingPolicy().equalsIgnoreCase("TimeShared"))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Baseline FirstFit + TimeShared is missing for scenario " + scenario));
            final ExperimentResult optimized = subset.stream()
                    .min(Comparator.comparingDouble((ExperimentResult result) -> result.metrics().makespanSeconds())
                            .thenComparingDouble(result -> result.metrics().totalCostUsd())
                            .thenComparingDouble(result -> result.metrics().p95WaitingSeconds()))
                    .orElseThrow();
            rows.add(new ScenarioComparison(
                    scenario,
                    baseline.metrics().experimentId(),
                    optimized.metrics().experimentId(),
                    optimized.metrics().allocationPolicy(),
                    optimized.metrics().schedulingPolicy(),
                    baseline.metrics().makespanSeconds(),
                    optimized.metrics().makespanSeconds(),
                    improvement(baseline.metrics().makespanSeconds(), optimized.metrics().makespanSeconds()),
                    baseline.metrics().totalCostUsd(),
                    optimized.metrics().totalCostUsd(),
                    improvement(baseline.metrics().totalCostUsd(), optimized.metrics().totalCostUsd()),
                    baseline.metrics().p95WaitingSeconds(),
                    optimized.metrics().p95WaitingSeconds(),
                    improvement(baseline.metrics().p95WaitingSeconds(), optimized.metrics().p95WaitingSeconds()),
                    baseline.metrics().cpuUtilizationPercent(),
                    optimized.metrics().cpuUtilizationPercent(),
                    optimized.metrics().cpuUtilizationPercent() - baseline.metrics().cpuUtilizationPercent(),
                    baseline.metrics().throughputPerHour(),
                    optimized.metrics().throughputPerHour(),
                    change(baseline.metrics().throughputPerHour(), optimized.metrics().throughputPerHour())));
        }
        return new ComparisonGenerator(rows);
    }

    public List<ScenarioComparison> comparisons() {
        return comparisons;
    }

    public void writeCsv(final Path path) throws IOException {
        final List<List<?>> rows = new ArrayList<>();
        for (ScenarioComparison c : comparisons) {
            rows.add(List.of(
                    c.scenarioId(), c.baselineExperimentId(), c.optimizedExperimentId(),
                    c.optimizedAllocationPolicy(), c.optimizedSchedulingPolicy(),
                    fmt(c.baselineMakespanSeconds()), fmt(c.optimizedMakespanSeconds()),
                    fmt(c.makespanImprovementPercent()),
                    fmt(c.baselineCostUsd()), fmt(c.optimizedCostUsd()), fmt(c.costImprovementPercent()),
                    fmt(c.baselineP95WaitingSeconds()), fmt(c.optimizedP95WaitingSeconds()),
                    fmt(c.p95WaitingImprovementPercent()),
                    fmt(c.baselineCpuUtilizationPercent()), fmt(c.optimizedCpuUtilizationPercent()),
                    fmt(c.cpuUtilizationChangePoints()),
                    fmt(c.baselineThroughputPerHour()), fmt(c.optimizedThroughputPerHour()),
                    fmt(c.throughputImprovementPercent()), OBJECTIVE));
        }
        CsvUtils.writeRows(path, List.of(
                "Scenario", "BaselineExperiment", "OptimizedExperiment",
                "OptimizedAllocationPolicy", "OptimizedSchedulingPolicy",
                "BaselineMakespanSeconds", "OptimizedMakespanSeconds", "MakespanImprovementPercent",
                "BaselineCostUSD", "OptimizedCostUSD", "CostImprovementPercent",
                "BaselineP95WaitingSeconds", "OptimizedP95WaitingSeconds", "P95WaitingImprovementPercent",
                "BaselineCPUUtilizationPercent", "OptimizedCPUUtilizationPercent", "CPUUtilizationChangePoints",
                "BaselineThroughputPerHour", "OptimizedThroughputPerHour", "ThroughputImprovementPercent",
                "SelectionObjective"), rows);
    }

    private static double improvement(final double baseline, final double optimized) {
        return baseline <= 0 ? 0 : (baseline - optimized) / baseline * 100.0;
    }

    private static double change(final double baseline, final double optimized) {
        return baseline <= 0 ? 0 : (optimized - baseline) / baseline * 100.0;
    }

    private static String fmt(final double value) {
        return String.format(Locale.US, "%.9f", value);
    }
}
