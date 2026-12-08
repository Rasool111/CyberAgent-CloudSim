package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.metrics.HostUtilization;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.data.category.DefaultCategoryDataset;

import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Generates the report figures directly from measured experiment results.
 * No chart value is typed in by hand.
 */
public final class ChartGenerator {
    private static final int WIDTH = 1600;
    private static final int HEIGHT = 900;
    private static final Color[] SERIES_COLORS = {
            new Color(0x1F4E79), new Color(0x2E75B6), new Color(0x548235),
            new Color(0x70AD47), new Color(0xC55A11), new Color(0xF4B183)
    };

    public List<Path> generateComparisonCharts(
            final ComparisonGenerator comparison,
            final Path outputDir) throws IOException {
        Files.createDirectories(outputDir);
        final List<Path> outputs = new ArrayList<>();
        outputs.add(writeComparisonChart(outputDir.resolve("baseline-vs-optimized-makespan.png"),
                "Baseline vs Optimized Makespan", "Makespan (seconds)", comparison,
                ScenarioComparisonMetric.MAKESPAN));
        outputs.add(writeComparisonChart(outputDir.resolve("baseline-vs-optimized-cost.png"),
                "Baseline vs Optimized Cost", "Total cost (illustrative USD)", comparison,
                ScenarioComparisonMetric.COST));
        outputs.add(writeComparisonChart(outputDir.resolve("baseline-vs-optimized-waiting.png"),
                "Baseline vs Optimized P95 Waiting Time", "P95 waiting time (seconds)", comparison,
                ScenarioComparisonMetric.P95_WAITING));
        return List.copyOf(outputs);
    }

    public List<Path> generateVmCharts(
            final VmConfigurationComparison comparison,
            final Path outputDir) throws IOException {
        Files.createDirectories(outputDir);
        final List<Path> outputs = new ArrayList<>();
        outputs.add(writeVmChart(outputDir.resolve("vm-reservation-cost-per-hour.png"),
                "VM Reservation Cost per Hour", "Illustrative USD per hour",
                comparison, VmConfigurationComparison.VmComparisonRow::reservationCostPerHourUsd));
        outputs.add(writeVmChart(outputDir.resolve("vm-measured-cost-per-cloudlet.png"),
                "Measured VM Cost per Cloudlet", "Illustrative USD per cloudlet",
                comparison, VmConfigurationComparison.VmComparisonRow::averageMeasuredCostPerCloudletUsd));
        return List.copyOf(outputs);
    }

    public List<Path> generateAll(final List<ExperimentResult> results, final Path outputDir) throws IOException {
        if (results == null || results.isEmpty()) {
            throw new IllegalArgumentException("Charts require at least one measured experiment result");
        }
        Files.createDirectories(outputDir);
        final List<Path> outputs = new ArrayList<>();

        outputs.add(writePolicyChart(outputDir, "makespan-by-policy.png",
                "Makespan by Scheduling Configuration", "Measured makespan (seconds)",
                results, r -> r.metrics().makespanSeconds()));
        outputs.add(writePolicyChart(outputDir, "execution-time-by-policy.png",
                "Average Cloudlet Execution Time", "Average execution time (seconds)",
                results, r -> r.metrics().averageExecutionSeconds()));
        outputs.add(writePolicyChart(outputDir, "waiting-time-by-policy.png",
                "Average Cloudlet Waiting Time", "Average waiting time (seconds)",
                results, r -> r.metrics().averageWaitingSeconds()));
        outputs.add(writePolicyChart(outputDir, "cpu-utilization-by-policy.png",
                "Cluster CPU Utilization", "CPU utilization (%)",
                results, r -> r.metrics().cpuUtilizationPercent()));
        outputs.add(writePolicyChart(outputDir, "throughput-by-policy.png",
                "Cloudlet Throughput", "Completed cloudlets per hour",
                results, r -> r.metrics().throughputPerHour()));
        outputs.add(writePolicyChart(outputDir, "success-rate-by-policy.png",
                "Cloudlet Success Rate", "Success rate (%)",
                results, r -> r.metrics().successRatePercent()));
        outputs.add(writePolicyChart(outputDir, "total-cost-by-policy.png",
                "Measured Simulation Cost", "Total cost (illustrative USD)",
                results, r -> r.metrics().totalCostUsd()));
        outputs.add(writeCostBreakdownChart(results, outputDir.resolve("cost-breakdown-by-scenario.png")));
        outputs.add(writeHostUtilizationChart(results, outputDir.resolve("host-utilization-by-policy.png")));

        return List.copyOf(outputs);
    }

    private Path writePolicyChart(
            final Path outputDir,
            final String fileName,
            final String title,
            final String yLabel,
            final List<ExperimentResult> results,
            final ToDoubleFunction<ExperimentResult> metric) throws IOException {
        final DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (ExperimentResult result : results) {
            dataset.addValue(metric.applyAsDouble(result),
                    policy(result), scenarioLabel(result.metrics().scenarioId()));
        }
        final JFreeChart chart = ChartFactory.createBarChart(
                title, "Workload scenario", yLabel, dataset,
                PlotOrientation.VERTICAL, true, false, false);
        style(chart);
        final Path output = outputDir.resolve(fileName);
        ChartUtils.saveChartAsPNG(output.toFile(), chart, WIDTH, HEIGHT);
        return output;
    }

    private Path writeCostBreakdownChart(
            final List<ExperimentResult> results,
            final Path output) throws IOException {
        final DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (String scenario : List.of("normal", "high", "peak")) {
            final List<ExperimentResult> scenarioResults = results.stream()
                    .filter(r -> r.metrics().scenarioId().equals(scenario))
                    .toList();
            dataset.addValue(average(scenarioResults, r -> r.costBreakdown().cpuCost()),
                    "CPU", scenarioLabel(scenario));
            dataset.addValue(average(scenarioResults, r -> r.costBreakdown().memoryCost()),
                    "Memory", scenarioLabel(scenario));
            dataset.addValue(average(scenarioResults, r -> r.costBreakdown().storageCost()),
                    "Storage", scenarioLabel(scenario));
            dataset.addValue(average(scenarioResults, r -> r.costBreakdown().bandwidthCost()),
                    "Bandwidth", scenarioLabel(scenario));
            dataset.addValue(average(scenarioResults, r -> r.costBreakdown().platformCost()),
                    "Platform", scenarioLabel(scenario));
        }
        final JFreeChart chart = ChartFactory.createStackedBarChart(
                "Average Measured Cost Components by Scenario",
                "Workload scenario", "Average cost per experiment (illustrative USD)",
                dataset, PlotOrientation.VERTICAL, true, false, false);
        style(chart);
        ChartUtils.saveChartAsPNG(output.toFile(), chart, WIDTH, HEIGHT);
        return output;
    }

    private Path writeHostUtilizationChart(
            final List<ExperimentResult> results,
            final Path output) throws IOException {
        final DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (String allocation : List.of("FirstFit", "BestFit", "WorstFit")) {
            for (int host = 0; host < 4; host++) {
                final int hostId = host;
                final double average = results.stream()
                        .filter(r -> r.metrics().allocationPolicy().equals(allocation))
                        .flatMap(r -> r.hostUtilizations().stream())
                        .filter(h -> h.hostId() == hostId)
                        .mapToDouble(HostUtilization::cpuUtilizationPercent)
                        .average()
                        .orElse(0);
                dataset.addValue(average, allocation, "Host " + (host + 1));
            }
        }
        final JFreeChart chart = ChartFactory.createBarChart(
                "Average Host CPU Utilization by Allocation Policy",
                "Physical host", "CPU utilization (%)", dataset,
                PlotOrientation.VERTICAL, true, false, false);
        style(chart);
        ChartUtils.saveChartAsPNG(output.toFile(), chart, WIDTH, HEIGHT);
        return output;
    }

    private Path writeComparisonChart(
            final Path output,
            final String title,
            final String yLabel,
            final ComparisonGenerator comparison,
            final ScenarioComparisonMetric metric) throws IOException {
        final DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (ComparisonGenerator.ScenarioComparison row : comparison.comparisons()) {
            dataset.addValue(metric.baseline(row), "Baseline (FirstFit/TimeShared)",
                    scenarioLabel(row.scenarioId()));
            dataset.addValue(metric.optimized(row), "Optimized (measured best)",
                    scenarioLabel(row.scenarioId()));
        }
        final JFreeChart chart = ChartFactory.createBarChart(
                title, "Workload scenario", yLabel, dataset,
                PlotOrientation.VERTICAL, true, false, false);
        style(chart);
        ChartUtils.saveChartAsPNG(output.toFile(), chart, WIDTH, HEIGHT);
        return output;
    }

    private Path writeVmChart(
            final Path output,
            final String title,
            final String yLabel,
            final VmConfigurationComparison comparison,
            final ToDoubleFunction<VmConfigurationComparison.VmComparisonRow> metric) throws IOException {
        final DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (VmConfigurationComparison.VmComparisonRow row : comparison.rows()) {
            dataset.addValue(metric.applyAsDouble(row), "Measured VM configuration",
                    "VM " + row.vmId());
        }
        final JFreeChart chart = ChartFactory.createBarChart(
                title, "VM configuration", yLabel, dataset,
                PlotOrientation.VERTICAL, false, false, false);
        style(chart);
        ChartUtils.saveChartAsPNG(output.toFile(), chart, 1800, HEIGHT);
        return output;
    }

    private enum ScenarioComparisonMetric {
        MAKESPAN,
        COST,
        P95_WAITING;

        private double baseline(final ComparisonGenerator.ScenarioComparison row) {
            return switch (this) {
                case MAKESPAN -> row.baselineMakespanSeconds();
                case COST -> row.baselineCostUsd();
                case P95_WAITING -> row.baselineP95WaitingSeconds();
            };
        }

        private double optimized(final ComparisonGenerator.ScenarioComparison row) {
            return switch (this) {
                case MAKESPAN -> row.optimizedMakespanSeconds();
                case COST -> row.optimizedCostUsd();
                case P95_WAITING -> row.optimizedP95WaitingSeconds();
            };
        }
    }

    private static double average(
            final List<ExperimentResult> results,
            final ToDoubleFunction<ExperimentResult> metric) {
        return results.stream().mapToDouble(metric).average().orElse(0);
    }

    private static String policy(final ExperimentResult result) {
        final String allocation = switch (result.metrics().allocationPolicy()) {
            case "FirstFit" -> "FF";
            case "BestFit" -> "BF";
            case "WorstFit" -> "WF";
            default -> result.metrics().allocationPolicy();
        };
        final String scheduling = switch (result.metrics().schedulingPolicy()) {
            case "TimeShared" -> "TS";
            case "SpaceShared" -> "SS";
            default -> result.metrics().schedulingPolicy();
        };
        return allocation + "/" + scheduling;
    }

    private static String scenarioLabel(final String scenario) {
        return switch (scenario) {
            case "normal" -> "Normal";
            case "high" -> "High";
            case "peak" -> "Peak";
            default -> scenario;
        };
    }

    private static void style(final JFreeChart chart) {
        chart.setBackgroundPaint(Color.WHITE);
        chart.setAntiAlias(true);
        chart.getTitle().setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
        if (chart.getLegend() != null) {
            chart.getLegend().setItemFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        }
        final CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(new Color(0xF7, 0xF9, 0xFC));
        plot.setRangeGridlinePaint(new Color(0xC8, 0xD1, 0xDC));
        plot.setOutlinePaint(new Color(0xB0, 0xBA, 0xC8));
        final CategoryAxis domain = plot.getDomainAxis();
        domain.setLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        domain.setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        final NumberAxis range = (NumberAxis) plot.getRangeAxis();
        range.setLabelFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        range.setTickLabelFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        range.setUpperMargin(0.12);
        final StyledBarRenderer renderer = new StyledBarRenderer();
        plot.setRenderer(renderer);
        plot.getDomainAxis().setCategoryMargin(0.18);
        chart.getRenderingHints().put(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private static final class StyledBarRenderer extends BarRenderer {
        private StyledBarRenderer() {
            setBarPainter(new StandardBarPainter());
            setShadowVisible(false);
            setDrawBarOutline(false);
            setMaximumBarWidth(0.10);
        }

        @Override
        public java.awt.Paint getSeriesPaint(final int series) {
            return SERIES_COLORS[series % SERIES_COLORS.length];
        }
    }
}
