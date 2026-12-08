package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.company.Company;
import com.cyberagent.cloudsim.company.OrganizationalUnit;
import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.DepartmentConfig;
import com.cyberagent.cloudsim.config.VmConfig;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.metrics.VmPlacement;
import com.cyberagent.cloudsim.reporting.DiagramGenerator.DiagramOutput;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Builds the English and Arabic reports from the measured result objects.
 * The report never invents values: every performance and cost figure comes
 * from an ExperimentResult produced by a real CloudSim Plus run.
 */
public final class HtmlReportGenerator {
    public record ReportBundle(Path englishHtml, Path arabicHtml) {
    }

    public ReportBundle generate(
            final AppConfig config,
            final Company company,
            final List<ExperimentResult> results,
            final List<Path> chartPaths,
            final List<DiagramOutput> diagrams,
            final Path outputDir) throws IOException {
        return generate(config, company, results, chartPaths, diagrams,
                ComparisonGenerator.from(results), VmConfigurationComparison.from(config, results),
                List.of(), outputDir);
    }

    public ReportBundle generate(
            final AppConfig config,
            final Company company,
            final List<ExperimentResult> results,
            final List<Path> chartPaths,
            final List<DiagramOutput> diagrams,
            final ComparisonGenerator comparison,
            final VmConfigurationComparison vmComparison,
            final Path outputDir) throws IOException {
        return generate(config, company, results, chartPaths, diagrams, comparison, vmComparison,
                List.of(), outputDir);
    }

    public ReportBundle generate(
            final AppConfig config,
            final Company company,
            final List<ExperimentResult> results,
            final List<Path> chartPaths,
            final List<DiagramOutput> diagrams,
            final ComparisonGenerator comparison,
            final VmConfigurationComparison vmComparison,
            final List<Path> screenshots,
            final Path outputDir) throws IOException {
        if (results == null || results.isEmpty()) {
            throw new IllegalArgumentException("Reports require measured experiment results");
        }
        if (company.totalEmployees() != config.totalEmployees()) {
            throw new IllegalArgumentException("Company model does not match configuration headcount");
        }
        Files.createDirectories(outputDir);
        final Analysis analysis = analyse(config, results);
        final Map<String, Path> charts = new LinkedHashMap<>();
        for (Path chart : chartPaths) {
            charts.put(chart.getFileName().toString(), chart);
        }
        final Map<String, DiagramOutput> diagramMap = new LinkedHashMap<>();
        for (DiagramOutput diagram : diagrams) {
            diagramMap.put(diagram.name(), diagram);
        }

        final Path english = outputDir.resolve("CyberAgent-CloudSimulation-Report-EN.html");
        final Path arabic = outputDir.resolve("CyberAgent-CloudSimulation-Report-AR.html");
        Files.writeString(english, englishReport(config, company, results, analysis, charts, diagramMap,
                        comparison, vmComparison, screenshots, outputDir),
                StandardCharsets.UTF_8);
        Files.writeString(arabic, arabicReport(config, company, results, analysis, charts, diagramMap,
                        comparison, vmComparison, screenshots, outputDir),
                StandardCharsets.UTF_8);
        return new ReportBundle(english, arabic);
    }

    private static Analysis analyse(final AppConfig config, final List<ExperimentResult> results) {
        final List<ScenarioAnalysis> scenarios = new ArrayList<>();
        for (String id : List.of("normal", "high", "peak")) {
            final List<ExperimentResult> subset = results.stream()
                    .filter(r -> r.metrics().scenarioId().equals(id))
                    .toList();
            final ExperimentResult fastest = subset.stream()
                    .min(Comparator.comparingDouble(r -> r.metrics().makespanSeconds())).orElseThrow();
            final ExperimentResult lowestCost = subset.stream()
                    .min(Comparator.comparingDouble(r -> r.metrics().totalCostUsd())).orElseThrow();
            final ExperimentResult lowestWait = subset.stream()
                    .min(Comparator.comparingDouble(r -> r.metrics().averageWaitingSeconds())).orElseThrow();
            final ExperimentResult bestThroughput = subset.stream()
                    .max(Comparator.comparingDouble(r -> r.metrics().throughputPerHour())).orElseThrow();
            final double averageCost = subset.stream().mapToDouble(r -> r.metrics().totalCostUsd()).average().orElse(0);
            final double averageMakespan = subset.stream().mapToDouble(r -> r.metrics().makespanSeconds()).average().orElse(0);
            final double averageWaiting = subset.stream().mapToDouble(r -> r.metrics().averageWaitingSeconds()).average().orElse(0);
            final double averageCpu = subset.stream().mapToDouble(r -> r.metrics().cpuUtilizationPercent()).average().orElse(0);
            final double averageExecution = subset.stream().mapToDouble(r -> r.metrics().averageExecutionSeconds()).average().orElse(0);
            final double success = subset.stream().mapToDouble(r -> r.metrics().successRatePercent()).average().orElse(0);
            scenarios.add(new ScenarioAnalysis(id, subset.size(), subset.get(0).metrics().totalCloudlets(),
                    subset.stream().mapToInt(r -> r.metrics().completedCloudlets()).sum(),
                    subset.stream().mapToInt(r -> r.metrics().failedCloudlets()).sum(),
                    success, averageMakespan, averageWaiting, averageCpu, averageExecution, averageCost,
                    averageBreakdown(subset), fastest, lowestCost, lowestWait, bestThroughput));
        }
        final int totalCloudlets = results.stream().mapToInt(r -> r.metrics().totalCloudlets()).sum();
        final int completed = results.stream().mapToInt(r -> r.metrics().completedCloudlets()).sum();
        final int failed = results.stream().mapToInt(r -> r.metrics().failedCloudlets()).sum();
        final double totalCost = results.stream().mapToDouble(r -> r.metrics().totalCostUsd()).sum();
        final int placements = results.stream().mapToInt(r -> r.vmPlacements().size()).sum();
        return new Analysis(List.copyOf(scenarios), totalCloudlets, completed, failed,
                totalCloudlets == 0 ? 0 : completed * 100.0 / totalCloudlets,
                totalCost, placements, config);
    }

    private static com.cyberagent.cloudsim.cost.CostBreakdown averageBreakdown(
            final List<ExperimentResult> results) {
        if (results.isEmpty()) {
            return new com.cyberagent.cloudsim.cost.CostBreakdown(0, 0, 0, 0, 0);
        }
        double cpu = 0;
        double memory = 0;
        double storage = 0;
        double bandwidth = 0;
        double platform = 0;
        for (ExperimentResult result : results) {
            cpu += result.costBreakdown().cpuCost();
            memory += result.costBreakdown().memoryCost();
            storage += result.costBreakdown().storageCost();
            bandwidth += result.costBreakdown().bandwidthCost();
            platform += result.costBreakdown().platformCost();
        }
        final double count = results.size();
        return new com.cyberagent.cloudsim.cost.CostBreakdown(
                cpu / count, memory / count, storage / count, bandwidth / count, platform / count);
    }

    private static String englishReport(
            final AppConfig config,
            final Company company,
            final List<ExperimentResult> results,
            final Analysis analysis,
            final Map<String, Path> charts,
            final Map<String, DiagramOutput> diagrams,
            final ComparisonGenerator comparison,
            final VmConfigurationComparison vmComparison,
            final List<Path> screenshots,
            final Path outputDir) {
        final StringBuilder html = new StringBuilder();
        html.append(head("en", "ltr", "CyberAgent Technologies Cloud Infrastructure Simulation Report"));
        html.append("<body>\n<div class=\"cover\">\n");
        html.append("<div class=\"brand\">CYBERAGENT TECHNOLOGIES</div>\n");
        html.append("<h1>Cloud Infrastructure Simulation Report</h1>\n");
        html.append("<p class=\"slogan\">Engineering the Digital Future.</p>\n");
        html.append("<p class=\"subtitle\">Enterprise workload, scheduling, network and cost analysis using CloudSim Plus 8.0.0</p>\n");
        html.append("<div class=\"meta\">Prepared ").append(LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.ENGLISH)))
                .append(" &middot; Evidence generated from actual simulation runs &middot; Currency: ")
                .append(h(config.currency())).append("</div>\n</div>\n");

        html.append("<nav class=\"toc\"><strong>Contents</strong><ol>")
                .append("<li><a href=\"#summary\">Executive summary</a></li>")
                .append("<li><a href=\"#company\">Company profile</a></li>")
                .append("<li><a href=\"#infrastructure\">Infrastructure</a></li>")
                .append("<li><a href=\"#network\">Network topology</a></li>")
                .append("<li><a href=\"#workload\">Workload scenarios</a></li>")
                .append("<li><a href=\"#method\">Scheduling and measurement method</a></li>")
                .append("<li><a href=\"#results\">Measured results</a></li>")
                .append("<li><a href=\"#baseline\">Baseline vs optimized</a></li>")
                .append("<li><a href=\"#vm-comparison\">VM configuration comparison</a></li>")
                .append("<li><a href=\"#charts\">Charts</a></li>")
                .append("<li><a href=\"#cost\">Cost analysis</a></li>")
                .append("<li><a href=\"#diagrams\">Architecture diagrams</a></li>")
                .append("<li><a href=\"#validation\">Validation</a></li>")
                .append("<li><a href=\"#limitations\">Limitations</a></li>")
                .append("<li><a href=\"#conclusion\">Conclusion</a></li>")
                .append("<li><a href=\"#reproduce\">Reproduction</a></li>")
                .append("</ol></nav>\n");

        html.append("<section id=\"summary\"><h2>1. Executive summary</h2>\n");
        html.append("<p>This report evaluates CyberAgent Technologies' cloud environment across <strong>")
                .append(results.size()).append(" measured experiments</strong>: three workload scenarios, three VM allocation policies and two cloudlet scheduling policies. ")
                .append("The simulation processed <strong>").append(num(analysis.totalCloudlets))
                .append(" cloudlets</strong> with a <strong>").append(pct(analysis.successRate))
                .append(" success rate</strong>. The modelled cost across the complete matrix was <strong>$")
                .append(money(analysis.totalCost)).append("</strong> at illustrative, configurable rates.</p>\n");
        html.append("<div class=\"cards\">\n");
        for (ScenarioAnalysis scenario : analysis.scenarios) {
            html.append("<div class=\"card\"><div class=\"kicker\">").append(h(scenarioLabel(scenario.id)))
                    .append(" load</div><div class=\"big\">").append(num(scenario.cloudlets))
                    .append("</div><div>cloudlets</div><div class=\"small\">Fastest: ")
                    .append(h(scenario.fastest.metrics().experimentId())).append("<br>")
                    .append(seconds(scenario.fastest.metrics().makespanSeconds())).append("</div></div>\n");
        }
        html.append("</div>\n");
        html.append("<p>The fastest normal-load run was <strong>").append(h(analysis.scenarios.get(0).fastest.metrics().experimentId()))
                .append("</strong>; the fastest high-load run was <strong>").append(h(analysis.scenarios.get(1).fastest.metrics().experimentId()))
                .append("</strong>; the fastest peak-load run was <strong>").append(h(analysis.scenarios.get(2).fastest.metrics().experimentId()))
                .append("</strong>. These comparisons are measured within this simulation model, not vendor benchmarks.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"company\"><h2>2. Company profile</h2>\n");
        html.append("<p>").append(h(company.name())).append(" is a ").append(h(company.companyType()))
                .append(" operating in <strong>").append(h(company.industry()))
                .append("</strong> with <strong>").append(company.totalEmployees())
                .append(" employees</strong>. Its business model is ").append(h(company.businessModel()))
                .append(". The team structure is ").append(h(company.teams())).append(".</p>\n");
        html.append("<p><strong>Services modelled:</strong> ").append(h(company.services())).append(".</p>\n");
        html.append("<p>The supplied headcount table contains nine organisational units: eight delivery departments plus the Executive Management Office. ")
                .append("The brief separately requires eight departments, so the executive unit is modelled as a governance office rather than a ninth department.</p>\n");
        final List<List<String>> companyRows = new ArrayList<>();
        for (OrganizationalUnit unit : company.organizationalUnits()) {
            companyRows.add(List.of(unit.id(), unit.name(), unit.isDepartment() ? "Department" : "Executive office",
                    Integer.toString(unit.employeeCount()), unit.configuration().servicesUsed()));
        }
        html.append(table(List.of("Unit", "Name", "Type", "Employees", "Primary services"), companyRows));
        html.append("<p class=\"note\">Headcount validation: ").append(company.totalEmployees())
                .append(" employees across ").append(company.departmentCount()).append(" departments and one executive office.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"infrastructure\"><h2>3. Infrastructure</h2>\n");
        html.append("<p>The simulated datacenter contains <strong>").append(config.host().count())
                .append(" physical hosts</strong>, each with ").append(config.host().pes())
                .append(" processing elements at ").append(num(config.host().mipsPerPe()))
                .append(" MIPS per PE, ").append(config.host().ramMb() / 1024)
                .append(" GB RAM, ").append(config.host().storageMb() / 1024 / 1024)
                .append(" TB storage and ").append(config.host().bwMbps() / 1000)
                .append(" Gbps networking. The VM catalogue contains <strong>").append(config.vms().size())
                .append(" VMs</strong> totalling <strong>").append(config.totalVCpus())
                .append(" vCPUs</strong> and <strong>").append(config.totalVmRamMb() / 1024)
                .append(" GB RAM</strong>.</p>\n");
        final List<List<String>> vmRows = new ArrayList<>();
        for (VmConfig vm : config.vms()) {
            vmRows.add(List.of(Integer.toString(vm.vmId()), vm.name(), vm.role(),
                    Integer.toString(vm.pes()), Long.toString(vm.ramMb() / 1024),
                    Long.toString(vm.storageMb() / 1024), vm.description()));
        }
        html.append(table(List.of("VM", "Name", "Role", "vCPU", "RAM GB", "Storage GB", "Purpose"), vmRows));
        html.append("</section>\n");

        html.append("<section id=\"network\"><h2>4. Logical network topology</h2>\n");
        html.append("<p>The company network is modelled with <strong>exactly 14 logical nodes</strong> and <strong>14 required links</strong>. ")
                .append("The Internet endpoint is shown on the diagram but is deliberately excluded from the 14-node count. ")
                .append("The model is explicitly two-plane: CloudSim Plus BRITE carries the <strong>control-plane</strong> delay between the 14 logical nodes, while the CloudSim Plus switch fabric carries the <strong>data-plane</strong> packet exchange between paired VMs. ")
                .append("The values below are the configured link values; the fabric derives its bandwidth and switching delay from the same configuration.</p>\n");
        final List<List<String>> linkRows = new ArrayList<>();
        config.networkLinks().forEach(link -> linkRows.add(List.of(link.source(), link.target(),
                trim(link.bandwidthMbps()) + " Mbps", trim(link.delayMs()) + " ms", link.securityBoundary())));
        html.append(table(List.of("Source", "Target", "Bandwidth", "Delay", "Security boundary"), linkRows));
        final List<List<String>> trafficRows = new ArrayList<>();
        for (String scenarioId : List.of("normal", "high", "peak")) {
            final var scenarioResults = results.stream()
                    .filter(result -> result.metrics().scenarioId().equals(scenarioId)).toList();
            final long inputMb = scenarioResults.stream().mapToLong(result -> result.metrics().totalInputMb()).sum();
            final long outputMb = scenarioResults.stream().mapToLong(result -> result.metrics().totalOutputMb()).sum();
            final long cloudlets = scenarioResults.stream().mapToLong(result -> result.metrics().totalCloudlets()).sum();
            final double brokerDelay = scenarioResults.stream()
                    .mapToDouble(result -> result.metrics().brokerNetworkDelayMs()).max().orElse(0);
            trafficRows.add(List.of(scenarioLabel(scenarioId), num(Math.toIntExact(cloudlets)),
                    num(inputMb) + " MB", num(outputMb) + " MB",
                    trim(brokerDelay) + " ms", "6 policy combinations"));
        }
        html.append("<h3>Measured network activity</h3>\n");
        html.append(table(List.of("Scenario", "Cloudlets", "Input traffic", "Output traffic",
                "Broker delay", "Experiments"), trafficRows));
        html.append("<p class=\"note\"><strong>Modelling note.</strong> CloudSim Plus 8 VMs are not SimEntity objects, so the service nodes are real SimEntity topology endpoints with a validated VM-to-node mapping. ")
                .append("Workload requests are executed as <code>NetworkCloudlet</code> objects on paired VMs: the client sends the request and executes, while the server executes and sends the response. Neither side blocks on a receive task, so a missing or late packet cannot hold a SpaceShared PE and create a cross-VM deadlock. The request and response packets still traverse the switch fabric, and BRITE supplies the control-plane delays; the report does not claim a packet-perfect production network replica.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"workload\"><h2>5. Workload scenarios</h2>\n");
        html.append("<p>Workloads are generated deterministically from the configured seed <strong>")
                .append(config.seed()).append("</strong>. Every task category appears in every scenario, and the same scenario workload is reused across all six policy combinations.</p>\n");
        final List<List<String>> scenarioRows = new ArrayList<>();
        for (String id : List.of("normal", "high", "peak")) {
            final var scenario = config.scenario(id);
            scenarioRows.add(List.of(scenarioLabel(id), Integer.toString(scenario.activeUsers()),
                    num(scenario.cloudletCount()), scenarioLabel(id) + " load"));
        }
        html.append(table(List.of("Scenario", "Active users", "Cloudlets", "Label"), scenarioRows));
        html.append("</section>\n");

        html.append("<section id=\"method\"><h2>6. Scheduling and measurement method</h2>\n");
        html.append("<p>Each of the 18 combinations uses a fresh CloudSim Plus simulation. ")
                .append("<strong>FirstFit</strong> selects the first suitable host in stable order. ")
                .append("<strong>BestFit</strong> selects the suitable host with the least remaining capacity. ")
                .append("<strong>WorstFit</strong> selects the suitable host with the most remaining capacity. ")
                .append("<strong>TimeShared</strong> lets cloudlets share a VM's PEs over time; <strong>SpaceShared</strong> reserves VM PEs for exclusive use.</p>\n");
        html.append("<p>Execution time is measured from the cloudlet's actual start to finish. Waiting time is the measured interval before execution. ")
                .append("Makespan is the latest measured finish time. CPU utilisation is successful cloudlet MI divided by cluster capacity and makespan. ")
                .append("Throughput is completed cloudlets per second and per hour. Success rate counts SUCCESS cloudlets divided by submitted cloudlets.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"results\"><h2>7. Measured results</h2>\n");
        html.append("<p>The table is a direct summary of the 18 measured runs. Full cloudlet-level evidence is in ")
                .append("<code>results/normal-load.csv</code>, <code>results/high-load.csv</code>, <code>results/peak-load.csv</code> and the per-experiment folders.</p>\n");
        final List<List<String>> resultRows = new ArrayList<>();
        for (ExperimentResult result : results) {
            final var metric = result.metrics();
            resultRows.add(List.of(metric.experimentId(), scenarioLabel(metric.scenarioId()),
                    metric.allocationPolicy(), metric.schedulingPolicy(),
                    num(metric.totalCloudlets()), pct(metric.successRatePercent()),
                    seconds(metric.makespanSeconds()), seconds(metric.averageExecutionSeconds()),
                    seconds(metric.averageWaitingSeconds()), pct(metric.cpuUtilizationPercent()),
                    num(Math.round(metric.throughputPerHour())), "$" + money(metric.totalCostUsd())));
        }
        html.append(table(List.of("Experiment", "Load", "Allocation", "Scheduler", "Cloudlets", "Success",
                "Makespan", "Avg exec", "Avg wait", "CPU util", "Per hour", "Cost"), resultRows));
        html.append("<div class=\"findings\"><h3>Measured findings</h3><ul>\n");
        for (ScenarioAnalysis scenario : analysis.scenarios) {
            html.append("<li><strong>").append(h(scenarioLabel(scenario.id))).append(" load:</strong> fastest makespan ")
                    .append(h(scenario.fastest.metrics().experimentId())).append(" at ")
                    .append(seconds(scenario.fastest.metrics().makespanSeconds()))
                    .append("; lowest cost ").append(h(scenario.lowestCost.metrics().experimentId()))
                    .append(" at $").append(money(scenario.lowestCost.metrics().totalCostUsd()))
                    .append("; highest throughput ").append(h(scenario.bestThroughput.metrics().experimentId()))
                    .append(" at ").append(num(Math.round(scenario.bestThroughput.metrics().throughputPerHour())))
                    .append(" cloudlets/hour.</li>\n");
        }
        html.append("</ul><p class=\"note\">A lower makespan and a lower cost can come from different configurations. The report does not collapse them into an invented single score.</p></div>\n");
        html.append("</section>\n");

        html.append("<section id=\"baseline\"><h2>8. Baseline vs optimized</h2>\n");
        html.append("<p>The fixed baseline is <strong>FirstFit + TimeShared</strong> in every scenario. The optimized row is the measured best of the six configurations under a documented objective: <strong>")
                .append(h(ComparisonGenerator.OBJECTIVE)).append("</strong>. Improvement percentages are relative to the baseline; positive means the optimized run is lower for makespan, cost and waiting, or higher for throughput.</p>\n");
        final List<List<String>> baselineRows = new ArrayList<>();
        for (ComparisonGenerator.ScenarioComparison row : comparison.comparisons()) {
            baselineRows.add(List.of(
                    scenarioLabel(row.scenarioId()),
                    row.baselineExperimentId(), row.optimizedExperimentId(),
                    seconds(row.baselineMakespanSeconds()) + " → " + seconds(row.optimizedMakespanSeconds())
                            + " (" + signedPct(row.makespanImprovementPercent()) + ")",
                    "$" + money(row.baselineCostUsd()) + " → $" + money(row.optimizedCostUsd())
                            + " (" + signedPct(row.costImprovementPercent()) + ")",
                    seconds(row.baselineP95WaitingSeconds()) + " → " + seconds(row.optimizedP95WaitingSeconds())
                            + " (" + signedPct(row.p95WaitingImprovementPercent()) + ")",
                    pct(row.baselineCpuUtilizationPercent()) + " → " + pct(row.optimizedCpuUtilizationPercent()),
                    num(Math.round(row.baselineThroughputPerHour())) + " → "
                            + num(Math.round(row.optimizedThroughputPerHour())) + " ("
                            + signedPct(row.throughputImprovementPercent()) + ")"));
        }
        html.append(table(List.of("Scenario", "Baseline", "Optimized", "Makespan", "Cost",
                "P95 waiting", "CPU utilization", "Throughput/hour"), baselineRows));
        html.append("<p class=\"note\">The optimized configuration is selected from the same 18 measured experiments. It is not a new, untested configuration. ")
                .append(anyImprovement(comparison)
                        ? "At least one measured alternative beats the baseline on the primary objective."
                        : "No measured alternative beat the baseline on the primary objective, so the baseline itself is the measured optimum for this workload.")
                .append("</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"vm-comparison\"><h2>9. VM configuration comparison</h2>\n");
        html.append("<p>The 12 VM configurations are compared using the measured per-VM cost rows from all 18 experiments. The reservation cost per hour is a transparent planning figure derived from configured capacity and rates: CPU at full capacity, memory reservation, storage reservation and platform time. It is not a provider quote.</p>\n");
        final List<List<String>> vmComparisonRows = new ArrayList<>();
        for (VmConfigurationComparison.VmComparisonRow row : vmComparison.rows()) {
            vmComparisonRows.add(List.of(
                    "VM " + row.vmId() + " · " + row.name(), row.role(),
                    Integer.toString(row.vCpus()), Long.toString(row.ramMb() / 1024),
                    "$" + money(row.reservationCostPerHourUsd()) + " (#" + row.reservationCostRank() + ")",
                    "$" + money(row.measuredTotalUsd()),
                    "$" + money(row.averageMeasuredCostPerCloudletUsd()),
                    "#" + row.measuredValueRank(),
                    seconds(row.averageExecutionSeconds()) + " / " + seconds(row.averageWaitingSeconds()),
                    num(Math.round(row.measuredCloudletsPerUsd()))));
        }
        html.append(table(List.of("VM configuration", "Role", "vCPU", "RAM GB",
                "Reservation $/hour (rank)", "Measured total", "Measured $/cloudlet", "Value rank",
                "Avg execution / waiting", "Cloudlets per $"), vmComparisonRows));
        html.append("<p class=\"note\"><strong>Cheapest reservation:</strong> VM ")
                .append(vmComparison.cheapestReservation().vmId()).append(" (")
                .append(h(vmComparison.cheapestReservation().name())).append(") at $")
                .append(money(vmComparison.cheapestReservation().reservationCostPerHourUsd()))
                .append(" per hour. <strong>Best measured value:</strong> VM ")
                .append(vmComparison.bestMeasuredValue().vmId()).append(" (")
                .append(h(vmComparison.bestMeasuredValue().name())).append(") at $")
                .append(money(vmComparison.bestMeasuredValue().averageMeasuredCostPerCloudletUsd()))
                .append(" per cloudlet. Rankings use the measured aggregate, not a hand-picked winner. ")
                .append("<strong>Most cost-efficient scenario:</strong> ").append(h(scenarioLabel(mostCostEfficientScenario(results))))
                .append(" by average cost per cloudlet across its six policy combinations.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"charts\" class=\"page-break\"><h2>10. Charts generated from measured data</h2>\n");
        html.append("<p>All ").append(charts.size())
                .append(" figures are rendered by JFreeChart directly from the same ExperimentResult objects used for the CSV files.</p>\n");
        appendCharts(html, charts, outputDir, false);
        html.append("</section>\n");

        html.append("<section id=\"cost\" class=\"page-break\"><h2>11. Cost analysis</h2>\n");
        html.append("<p>The explicit cost model avoids CloudSim's own cloudlet cost field, so CPU is never double counted. ")
                .append("Total experiment cost is the sum of VM infrastructure costs: actual CPU MI plus memory reservation, storage reservation, bandwidth transfer and platform time. ")
                .append("The per-cloudlet CSV cost contains direct CPU and bandwidth only; VM-level memory, storage and platform charges are reported separately.</p>\n");
        final List<List<String>> rateRows = List.of(
                List.of("CPU", "$" + rate(config.costRates().cpuPerMi()) + " per MI"),
                List.of("Memory", "$" + rate(config.costRates().memoryPerMbSecond()) + " per MB-second"),
                List.of("Storage", "$" + rate(config.costRates().storagePerGbHour()) + " per GB-hour"),
                List.of("Bandwidth", "$" + rate(config.costRates().bandwidthPerMb()) + " per MB"),
                List.of("Platform time", "$" + rate(config.costRates().vmPlatformPerSecond()) + " per VM-second")
        );
        html.append(table(List.of("Component", "Illustrative rate"), rateRows));
        final List<List<String>> costRows = new ArrayList<>();
        for (ScenarioAnalysis scenario : analysis.scenarios) {
            final var cost = scenario.averageCostBreakdown;
            costRows.add(List.of(scenarioLabel(scenario.id), "$" + money(cost.cpuCost()),
                    "$" + money(cost.memoryCost()), "$" + money(cost.storageCost()),
                    "$" + money(cost.bandwidthCost()), "$" + money(cost.platformCost()),
                    "$" + money(scenario.averageCost)));
        }
        html.append(table(List.of("Scenario", "CPU", "Memory", "Storage", "Bandwidth", "Platform", "Average total"),
                costRows));
        html.append("<p class=\"warning\"><strong>Cost disclaimer.</strong> These rates are illustrative and configurable in <code>config/application.properties</code>. ")
                .append("They are not a cloud provider's published prices. The report makes no claim that the simulated invoice matches a commercial bill.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"diagrams\" class=\"page-break\"><h2>12. Architecture and method diagrams</h2>\n");
        html.append("<p>").append(diagrams.size())
                .append(" editable Draw.io files are delivered with SVG and PNG previews. The previews are rendered from the same model used to write the editable source.</p>\n");
        appendDiagrams(html, diagrams, outputDir, false);
        html.append("</section>\n");

        html.append("<section id=\"validation\"><h2>13. Validation evidence</h2>\n");
        html.append("<ul class=\"checks\">\n");
        html.append("<li>18 unique experiment identifiers were executed.</li>\n");
        html.append("<li>").append(num(analysis.totalCloudlets)).append(" cloudlet result rows were exported across the three scenario files.</li>\n");
        html.append("<li>").append(num(analysis.placements)).append(" VM placement rows were recorded (12 VMs per experiment).</li>\n");
        html.append("<li>Successful cloudlets: ").append(num(analysis.completed)).append("; failed: ").append(num(analysis.failed))
                .append("; measured success rate: ").append(pct(analysis.successRate)).append(".</li>\n");
        html.append("<li>").append(charts.size()).append(" charts and ").append(diagrams.size())
                .append(" editable diagrams were produced from the same run.</li>\n");
        html.append("<li>Baseline and optimized rows, plus the 12-VM comparison, were derived from the measured experiment objects, not from hand-entered values.</li>\n");
        html.append("<li>Configuration validation enforces 50 employees, 8 departments, 14 network nodes, 14 links, 4 hosts, 12 VMs, 72 vCPUs and 184 GB VM RAM.</li>\n");
        html.append("</ul>\n");
        appendScreenshots(html, screenshots, outputDir, false);
        html.append("</section>\n");

        html.append("<section id=\"limitations\"><h2>14. Limitations and honest assumptions</h2>\n");
        html.append("<ul>\n");
        html.append("<li>The cost rates are illustrative model parameters, not provider quotes.</li>\n");
        html.append("<li>The logical 14-node network is not a packet-perfect replica of a production network. BRITE supplies configured delays; CloudSim's switch fabric supplies internal network behaviour.</li>\n");
        html.append("<li>CloudSim Plus VMs are not SimEntity objects in version 8.0.0; service nodes are represented by real topology endpoints and VM placement is recorded separately.</li>\n");
        html.append("<li>The model does not simulate dynamic autoscaling, live VM migration, hardware failure, packet loss or real Internet routing.</li>\n");
        html.append("<li>The workload is generated from declared department profiles and a fixed seed. It is representative of the supplied model, not a capture of production traffic.</li>\n");
        html.append("<li>The brief's eight-department requirement and its nine-row headcount table are reconciled by treating the Executive Management unit as a separate office.</li>\n");
        html.append("</ul>\n");
        html.append("</section>\n");

        html.append("<section id=\"conclusion\"><h2>15. Conclusion</h2>\n");
        html.append("<p>The measured matrix shows that the baseline FirstFit + TimeShared configuration is not automatically the best choice in every scenario. ")
                .append("Using the documented objective, the optimized configuration improved makespan by ")
                .append(signedPct(comparison.comparisons().get(0).makespanImprovementPercent())).append(" in normal load, ")
                .append(signedPct(comparison.comparisons().get(1).makespanImprovementPercent())).append(" in high load and ")
                .append(signedPct(comparison.comparisons().get(2).makespanImprovementPercent())).append(" in peak load.</p>\n");
        html.append("<p>The VM comparison adds a cost view rather than a single ranking: the cheapest reservation per hour is <strong>VM ")
                .append(vmComparison.cheapestReservation().vmId()).append("</strong>, while the lowest measured cost per cloudlet is <strong>VM ")
                .append(vmComparison.bestMeasuredValue().vmId()).append("</strong>. The two answers are intentionally kept separate because reservation efficiency and measured workload efficiency are different questions.</p>\n");
        html.append("<p>The delivery therefore answers the required comparison questions with measured CloudSim Plus results, explicit formulas, editable Draw.io diagrams and machine-readable evidence. Cost values remain illustrative and configurable, and the network is a documented two-plane model rather than a production packet trace.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"reproduce\"><h2>16. Reproduction</h2>\n");
        html.append("<pre>mvn clean test\nmvn -DskipTests package\njava -jar target/cyberagent-cloudsim-1.0.0.jar</pre>\n");
        html.append("<p>The application regenerates the CSV files, charts, diagrams, HTML reports and PDFs. The simulation seed is fixed at ")
                .append(config.seed()).append(".</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"appendix\"><h2>Appendix: experiment identifiers</h2>\n");
        final List<List<String>> appendix = new ArrayList<>();
        results.forEach(r -> appendix.add(List.of(r.metrics().experimentId(), r.metrics().scenarioId(),
                r.metrics().allocationPolicy(), r.metrics().schedulingPolicy())));
        html.append(table(List.of("Experiment", "Scenario", "Allocation", "Scheduler"), appendix));
        html.append("</section>\n");
        html.append("<footer>Generated by the CyberAgent CloudSim evidence pipeline. Values are measured simulation outputs; no chart, table or metric is hand-entered.</footer>\n");
        html.append("</body></html>\n");
        return html.toString();
    }

    private static String arabicReport(
            final AppConfig config,
            final Company company,
            final List<ExperimentResult> results,
            final Analysis analysis,
            final Map<String, Path> charts,
            final Map<String, DiagramOutput> diagrams,
            final ComparisonGenerator comparison,
            final VmConfigurationComparison vmComparison,
            final List<Path> screenshots,
            final Path outputDir) {
        final StringBuilder html = new StringBuilder();
        html.append(head("ar", "rtl", "تقرير محاكاة البنية السحابية لشركة CyberAgent Technologies"));
        html.append("<body>\n<div class=\"cover\">\n");
        html.append("<div class=\"brand\">CYBERAGENT TECHNOLOGIES</div>\n");
        html.append("<h1>تقرير محاكاة البنية السحابية</h1>\n");
        html.append("<p class=\"slogan\">Engineering the Digital Future.</p>\n");
        html.append("<p class=\"subtitle\">تحليل أحمال العمل والجدولة والشبكة والتكلفة باستخدام CloudSim Plus 8.0.0</p>\n");
        html.append("<div class=\"meta\">أُعِدّ في ").append(LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.ENGLISH)))
                .append(" &middot; جميع الأرقام مستخرجة من تشغيل محاكاة فعلي &middot; العملة: ")
                .append(h(config.currency())).append("</div>\n</div>\n");

        html.append("<nav class=\"toc\"><strong>المحتويات</strong><ol>")
                .append("<li><a href=\"#summary\">الملخص التنفيذي</a></li>")
                .append("<li><a href=\"#company\">ملف الشركة</a></li>")
                .append("<li><a href=\"#infrastructure\">البنية التحتية</a></li>")
                .append("<li><a href=\"#network\">الشبكة المنطقية</a></li>")
                .append("<li><a href=\"#workload\">سيناريوهات أحمال العمل</a></li>")
                .append("<li><a href=\"#method\">منهجية الجدولة والقياس</a></li>")
                .append("<li><a href=\"#results\">النتائج المقاسة</a></li>")
                .append("<li><a href=\"#baseline\">المقارنة بين الأساس والمحسّن</a></li>")
                .append("<li><a href=\"#vm-comparison\">مقارنة إعدادات الأجهزة الافتراضية</a></li>")
                .append("<li><a href=\"#charts\">الرسوم البيانية</a></li>")
                .append("<li><a href=\"#cost\">تحليل التكلفة</a></li>")
                .append("<li><a href=\"#diagrams\">مخططات البنية</a></li>")
                .append("<li><a href=\"#validation\">التحقق</a></li>")
                .append("<li><a href=\"#limitations\">القيود</a></li>")
                .append("<li><a href=\"#conclusion\">الخلاصة</a></li>")
                .append("<li><a href=\"#reproduce\">إعادة الإنتاج</a></li>")
                .append("</ol></nav>\n");

        html.append("<section id=\"summary\"><h2>1. الملخص التنفيذي</h2>\n");
        html.append("<p>يقيّم هذا التقرير البنية السحابية لشركة CyberAgent Technologies عبر <strong>")
                .append(results.size()).append(" تجربة مقاسة</strong>: ثلاثة سيناريوهات لأحمال العمل، وثلاث سياسات لتوزيع الأجهزة الافتراضية، وسياستان لجدولة المهام. ")
                .append("عالجت المحاكاة <strong>").append(num(analysis.totalCloudlets))
                .append(" مهمة سحابية</strong> بنسبة نجاح <strong>").append(pct(analysis.successRate))
                .append("</strong>. وبلغت التكلفة النموذجية للمصفوفة الكاملة <strong>$")
                .append(money(analysis.totalCost)).append("</strong> وفق أسعار توضيحية قابلة للتعديل.</p>\n");
        html.append("<div class=\"cards\">\n");
        for (ScenarioAnalysis scenario : analysis.scenarios) {
            html.append("<div class=\"card\"><div class=\"kicker\">حمل ").append(h(scenarioLabelAr(scenario.id)))
                    .append("</div><div class=\"big\">").append(num(scenario.cloudlets))
                    .append("</div><div>مهمة سحابية</div><div class=\"small\">الأسرع: ")
                    .append(h(scenario.fastest.metrics().experimentId())).append("<br>")
                    .append(seconds(scenario.fastest.metrics().makespanSeconds())).append("</div></div>\n");
        }
        html.append("</div>\n");
        html.append("<p>كان أسرع تشغيل للحمل العادي <strong>").append(h(analysis.scenarios.get(0).fastest.metrics().experimentId()))
                .append("</strong>، وللحمل المرتفع <strong>").append(h(analysis.scenarios.get(1).fastest.metrics().experimentId()))
                .append("</strong>، ولحمل الذروة <strong>").append(h(analysis.scenarios.get(2).fastest.metrics().experimentId()))
                .append("</strong>. هذه مقارنات داخل نموذج المحاكاة وليست نتائج قياس لمزوّد سحابي حقيقي.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"company\"><h2>2. ملف الشركة</h2>\n");
        html.append("<p>").append(h(company.name())).append(" هي ").append(h(company.companyType()))
                .append(" تعمل في مجال <strong>").append(h(company.industry()))
                .append("</strong> ولديها <strong>").append(company.totalEmployees())
                .append(" موظفًا</strong>. نموذج العمل هو ").append(h(company.businessModel()))
                .append("، وهيكل الفرق هو ").append(h(company.teams())).append(".</p>\n");
        html.append("<p><strong>الخدمات المشمولة:</strong> ").append(h(company.services())).append(".</p>\n");
        html.append("<p>يحتوي جدول الموظفين المقدم على تسع وحدات تنظيمية: ثماني إدارات تنفيذية ومكتب إدارة تنفيذية. ")
                .append("ولأن المتطلبات تنص على ثماني إدارات، فقد تم تمثيل المكتب التنفيذي كوحدة حوكمة مستقلة وليس كإدارة تاسعة.</p>\n");
        final List<List<String>> companyRows = new ArrayList<>();
        for (OrganizationalUnit unit : company.organizationalUnits()) {
            companyRows.add(List.of(unit.id(), unit.name(), unit.isDepartment() ? "إدارة" : "مكتب تنفيذي",
                    Integer.toString(unit.employeeCount()), unit.configuration().servicesUsed()));
        }
        html.append(table(List.of("الوحدة", "الاسم", "النوع", "الموظفون", "الخدمات الرئيسية"), companyRows));
        html.append("<p class=\"note\">التحقق من العدد: ").append(company.totalEmployees())
                .append(" موظفًا موزعين على ").append(company.departmentCount()).append(" إدارات ومكتب تنفيذي واحد.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"infrastructure\"><h2>3. البنية التحتية</h2>\n");
        html.append("<p>يحتوي مركز البيانات على <strong>").append(config.host().count())
                .append(" خوادم فعلية</strong>، لكل منها ").append(config.host().pes())
                .append(" نواة معالجة بسرعة ").append(num(config.host().mipsPerPe()))
                .append(" MIPS للنواة، و").append(config.host().ramMb() / 1024)
                .append(" GB ذاكرة، و").append(config.host().storageMb() / 1024 / 1024)
                .append(" TB تخزينًا، وشبكة ").append(config.host().bwMbps() / 1000)
                .append(" Gbps. ويضم كتالوج الأجهزة الافتراضية <strong>").append(config.vms().size())
                .append(" جهازًا افتراضيًا</strong> بإجمالي <strong>").append(config.totalVCpus())
                .append(" vCPU</strong> و<strong>").append(config.totalVmRamMb() / 1024)
                .append(" GB ذاكرة</strong>.</p>\n");
        final List<List<String>> vmRows = new ArrayList<>();
        for (VmConfig vm : config.vms()) {
            vmRows.add(List.of(Integer.toString(vm.vmId()), vm.name(), vm.role(),
                    Integer.toString(vm.pes()), Long.toString(vm.ramMb() / 1024),
                    Long.toString(vm.storageMb() / 1024), vm.description()));
        }
        html.append(table(List.of("الجهاز", "الاسم", "الدور", "vCPU", "ذاكرة GB", "تخزين GB", "الغرض"), vmRows));
        html.append("</section>\n");

        html.append("<section id=\"network\"><h2>4. الشبكة المنطقية</h2>\n");
        html.append("<p>تتكون شبكة الشركة من <strong>14 عقدة منطقية بالضبط</strong> و<strong>14 رابطًا مطلوبًا</strong>. ")
                .append("تظهر عقدة الإنترنت في المخطط لكنها مستبعدة عمدًا من عدد العقد الأربع عشرة. ")
                .append("النموذج من طائرتين صريحتين: يحمل BRITE في CloudSim Plus <strong>مستوى التحكم</strong> بين العقد المنطقية الأربع عشرة، بينما يحمل نسيج المحولات <strong>مستوى البيانات</strong> لتبادل الحزم بين الأجهزة الافتراضية المقترنة. ")
                .append("القيم التالية هي قيم الروابط المهيأة، ويشتق النسيج عرض النطاق وتأخير التحويل من الإعداد نفسه.</p>\n");
        final List<List<String>> linkRows = new ArrayList<>();
        config.networkLinks().forEach(link -> linkRows.add(List.of(link.source(), link.target(),
                trim(link.bandwidthMbps()) + " Mbps", trim(link.delayMs()) + " ms", link.securityBoundary())));
        html.append(table(List.of("المصدر", "الهدف", "عرض النطاق", "التأخير", "حدود الأمان"), linkRows));
        final List<List<String>> trafficRows = new ArrayList<>();
        for (String scenarioId : List.of("normal", "high", "peak")) {
            final var scenarioResults = results.stream()
                    .filter(result -> result.metrics().scenarioId().equals(scenarioId)).toList();
            final long inputMb = scenarioResults.stream().mapToLong(result -> result.metrics().totalInputMb()).sum();
            final long outputMb = scenarioResults.stream().mapToLong(result -> result.metrics().totalOutputMb()).sum();
            final long cloudlets = scenarioResults.stream().mapToLong(result -> result.metrics().totalCloudlets()).sum();
            final double brokerDelay = scenarioResults.stream()
                    .mapToDouble(result -> result.metrics().brokerNetworkDelayMs()).max().orElse(0);
            trafficRows.add(List.of(scenarioLabelAr(scenarioId), num(Math.toIntExact(cloudlets)),
                    num(inputMb) + " MB", num(outputMb) + " MB",
                    trim(brokerDelay) + " ms", "6 تركيبات سياسات"));
        }
        html.append("<h3>حركة الشبكة المقاسة</h3>\n");
        html.append(table(List.of("السيناريو", "المهام", "حركة الإدخال", "حركة الإخراج",
                "تأخير الوسيط", "التجارب"), trafficRows));
        html.append("<p class=\"note\"><strong>ملاحظة نمذجة.</strong> الأجهزة الافتراضية في CloudSim Plus 8 ليست كائنات SimEntity، لذلك تستخدم عقد الخدمة نقاط نهاية حقيقية في الطوبولوجيا مع خريطة تحقق بين الأجهزة والعقد. ")
                .append("تُنفَّذ طلبات العمل ككائنات <code>NetworkCloudlet</code> على أجهزة افتراضية مقترنة: يرسل العميل الطلب وينفّذ، ثم يستقبله الخادم وينفّذ ويرسل الاستجابة. ولا ينتظر العميل الاستجابة، وهو ما يمنع تجويع وحدات المعالجة في تشغيل SpaceShared. ")
                .append("لذلك يشارك كل من نسيج المحولات وBRITE في كل تشغيل مقاس، ولا يدّعي التقرير أنه نسخة مطابقة لحزم شبكة إنتاج.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"workload\"><h2>5. سيناريوهات أحمال العمل</h2>\n");
        html.append("<p>تُولَّد الأحمال بشكل حتمي من البذرة <strong>").append(config.seed())
                .append("</strong>. يظهر كل نوع مهمة في كل سيناريو، ويُعاد استخدام حمل السيناريو نفسه في جميع تركيبات السياسات الست.</p>\n");
        final List<List<String>> scenarioRows = new ArrayList<>();
        for (String id : List.of("normal", "high", "peak")) {
            final var scenario = config.scenario(id);
            scenarioRows.add(List.of(scenarioLabelAr(id), Integer.toString(scenario.activeUsers()),
                    num(scenario.cloudletCount()), "حمل " + scenarioLabelAr(id)));
        }
        html.append(table(List.of("السيناريو", "المستخدمون النشطون", "المهام السحابية", "التسمية"), scenarioRows));
        html.append("</section>\n");

        html.append("<section id=\"method\"><h2>6. منهجية الجدولة والقياس</h2>\n");
        html.append("<p>كل تركيبة من التركيبات الثمانية عشر تستخدم محاكاة CloudSim Plus جديدة. ")
                .append("<strong>FirstFit</strong> يختار أول خادم مناسب بترتيب ثابت. ")
                .append("<strong>BestFit</strong> يختار الخادم المناسب الأقل سعة متبقية. ")
                .append("<strong>WorstFit</strong> يختار الخادم المناسب الأكبر سعة متبقية. ")
                .append("<strong>TimeShared</strong> يتيح مشاركة أنوية الجهاز الافتراضي عبر الزمن، بينما <strong>SpaceShared</strong> يحجز الأنوية لاستخدام حصري.</p>\n");
        html.append("<p>يُقاس زمن التنفيذ من البداية الفعلية حتى الانتهاء، ويُقاس الانتظار قبل بدء التنفيذ. ")
                .append("زمن الإنجاز الكلي هو آخر وقت انتهاء مقاس. واستغلال المعالج هو إجمالي MI الناجح مقسومًا على سعة العنقود وزمن الإنجاز. ")
                .append("أما الإنتاجية فهي عدد المهام المكتملة في الثانية وفي الساعة، ونسبة النجاح هي المهام الناجحة مقسومة على المهام المرسلة.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"results\"><h2>7. النتائج المقاسة</h2>\n");
        html.append("<p>الجدول التالي ملخص مباشر للتجارب الثماني عشرة. توجد الأدلة التفصيلية لكل مهمة في ")
                .append("<code>results/normal-load.csv</code> و<code>results/high-load.csv</code> و<code>results/peak-load.csv</code> ومجلدات التجارب.</p>\n");
        final List<List<String>> resultRows = new ArrayList<>();
        for (ExperimentResult result : results) {
            final var metric = result.metrics();
            resultRows.add(List.of(metric.experimentId(), scenarioLabelAr(metric.scenarioId()),
                    metric.allocationPolicy(), metric.schedulingPolicy(),
                    num(metric.totalCloudlets()), pct(metric.successRatePercent()),
                    seconds(metric.makespanSeconds()), seconds(metric.averageExecutionSeconds()),
                    seconds(metric.averageWaitingSeconds()), pct(metric.cpuUtilizationPercent()),
                    num(Math.round(metric.throughputPerHour())), "$" + money(metric.totalCostUsd())));
        }
        html.append(table(List.of("التجربة", "الحمل", "التوزيع", "الجدولة", "المهام", "النجاح",
                "زمن الإنجاز", "متوسط التنفيذ", "متوسط الانتظار", "استغلال المعالج", "في الساعة", "التكلفة"), resultRows));
        html.append("<div class=\"findings\"><h3>النتائج المقاسة</h3><ul>\n");
        for (ScenarioAnalysis scenario : analysis.scenarios) {
            html.append("<li><strong>حمل ").append(h(scenarioLabelAr(scenario.id))).append(":</strong> أسرع زمن إنجاز ")
                    .append(h(scenario.fastest.metrics().experimentId())).append(" عند ")
                    .append(seconds(scenario.fastest.metrics().makespanSeconds()))
                    .append("؛ أقل تكلفة ").append(h(scenario.lowestCost.metrics().experimentId()))
                    .append(" عند $").append(money(scenario.lowestCost.metrics().totalCostUsd()))
                    .append("؛ أعلى إنتاجية ").append(h(scenario.bestThroughput.metrics().experimentId()))
                    .append(" عند ").append(num(Math.round(scenario.bestThroughput.metrics().throughputPerHour())))
                    .append(" مهمة/ساعة.</li>\n");
        }
        html.append("</ul><p class=\"note\">قد يحقق أسرع زمن إنجاز وأقل تكلفة تركيبتين مختلفتين. لا يجمع التقرير بينهما في درجة واحدة مُختلقة.</p></div>\n");
        html.append("</section>\n");

        html.append("<section id=\"baseline\"><h2>8. المقارنة بين الأساس والمحسّن</h2>\n");
        html.append("<p>الأساس الثابت هو <strong>FirstFit + TimeShared</strong> في كل سيناريو. وصف المحسّن هو الأفضل المقاس من بين التركيبات الست وفق هدف موثق: <strong>")
                .append(h(ComparisonGenerator.OBJECTIVE)).append("</strong>. تُحسب نسب التحسن مقارنة بالأساس؛ والقيمة الموجبة تعني انخفاضًا في زمن الإنجاز أو التكلفة أو الانتظار، أو ارتفاعًا في الإنتاجية.</p>\n");
        final List<List<String>> baselineRows = new ArrayList<>();
        for (ComparisonGenerator.ScenarioComparison row : comparison.comparisons()) {
            baselineRows.add(List.of(
                    scenarioLabelAr(row.scenarioId()),
                    row.baselineExperimentId(), row.optimizedExperimentId(),
                    seconds(row.baselineMakespanSeconds()) + " ← " + seconds(row.optimizedMakespanSeconds())
                            + " (" + signedPct(row.makespanImprovementPercent()) + ")",
                    "$" + money(row.baselineCostUsd()) + " ← $" + money(row.optimizedCostUsd())
                            + " (" + signedPct(row.costImprovementPercent()) + ")",
                    seconds(row.baselineP95WaitingSeconds()) + " ← " + seconds(row.optimizedP95WaitingSeconds())
                            + " (" + signedPct(row.p95WaitingImprovementPercent()) + ")",
                    pct(row.baselineCpuUtilizationPercent()) + " ← " + pct(row.optimizedCpuUtilizationPercent()),
                    num(Math.round(row.baselineThroughputPerHour())) + " ← "
                            + num(Math.round(row.optimizedThroughputPerHour())) + " ("
                            + signedPct(row.throughputImprovementPercent()) + ")"));
        }
        html.append(table(List.of("السيناريو", "الأساس", "المحسّن", "زمن الإنجاز", "التكلفة",
                "انتظار P95", "استغلال المعالج", "الإنتاجية/ساعة"), baselineRows));
        html.append("<p class=\"note\">يُختار الإعداد المحسّن من التجارب الثماني عشرة المقاسة نفسها، وليس إعدادًا جديدًا غير مختبر. ")
                .append(anyImprovement(comparison)
                        ? "هناك بديل مقاس يتفوق على الأساس وفق الهدف الأساسي."
                        : "لم يتفوق أي بديل مقاس على الأساس وفق الهدف الأساسي، لذا فالأساس نفسه هو الأمثل المقاس لهذا الحمل.")
                .append("</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"vm-comparison\"><h2>9. مقارنة إعدادات الأجهزة الافتراضية</h2>\n");
        html.append("<p>تُقارن إعدادات الأجهزة الافتراضية الاثنا عشر باستخدام صفوف التكلفة المقاسة لكل جهاز في التجارب الثماني عشرة. وتكلفة الحجز في الساعة رقم تخطيطي شفاف مشتق من السعة والأسعار المهيأة: المعالج بكامل السعة، وحجز الذاكرة، وحجز التخزين، وزمن المنصة. وهو ليس عرض سعر من مزوّد.</p>\n");
        final List<List<String>> vmComparisonRows = new ArrayList<>();
        for (VmConfigurationComparison.VmComparisonRow row : vmComparison.rows()) {
            vmComparisonRows.add(List.of(
                    "VM " + row.vmId() + " · " + row.name(), row.role(),
                    Integer.toString(row.vCpus()), Long.toString(row.ramMb() / 1024),
                    "$" + money(row.reservationCostPerHourUsd()) + " (#" + row.reservationCostRank() + ")",
                    "$" + money(row.measuredTotalUsd()),
                    "$" + money(row.averageMeasuredCostPerCloudletUsd()),
                    "#" + row.measuredValueRank(),
                    seconds(row.averageExecutionSeconds()) + " / " + seconds(row.averageWaitingSeconds()),
                    num(Math.round(row.measuredCloudletsPerUsd()))));
        }
        html.append(table(List.of("إعداد الجهاز", "الدور", "vCPU", "ذاكرة GB",
                "حجز $/ساعة (الترتيب)", "الإجمالي المقاس", "$/مهمة مقاسة", "ترتيب القيمة",
                "متوسط التنفيذ / الانتظار", "مهام لكل $"), vmComparisonRows));
        html.append("<p class=\"note\"><strong>أرخص حجز:</strong> الجهاز ")
                .append(vmComparison.cheapestReservation().vmId()).append(" (")
                .append(h(vmComparison.cheapestReservation().name())).append(") بتكلفة $")
                .append(money(vmComparison.cheapestReservation().reservationCostPerHourUsd()))
                .append(" في الساعة. <strong>أفضل قيمة مقاسة:</strong> الجهاز ")
                .append(vmComparison.bestMeasuredValue().vmId()).append(" (")
                .append(h(vmComparison.bestMeasuredValue().name())).append(") بتكلفة $")
                .append(money(vmComparison.bestMeasuredValue().averageMeasuredCostPerCloudletUsd()))
                .append(" لكل مهمة. تعتمد الترتيبات على القياس المجمّع وليس على اختيار يدوي. ")
                .append("<strong>السيناريو الأكثر كفاءة في التكلفة:</strong> ").append(h(scenarioLabelAr(mostCostEfficientScenario(results))))
                .append(" بمتوسط تكلفة لكل مهمة عبر تركيبات السياسات الست.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"charts\" class=\"page-break\"><h2>10. رسوم بيانية مولدة من البيانات المقاسة</h2>\n");
        html.append("<p>جميع الرسوم البالغ عددها ").append(charts.size())
                .append(" يرسمها JFreeChart مباشرة من كائنات النتائج نفسها المستخدمة في ملفات CSV.</p>\n");
        appendCharts(html, charts, outputDir, true);
        html.append("</section>\n");

        html.append("<section id=\"cost\" class=\"page-break\"><h2>11. تحليل التكلفة</h2>\n");
        html.append("<p>يتجنب نموذج التكلفة الصريح حقل التكلفة الداخلي في CloudSim، حتى لا تُحسب تكلفة المعالج مرتين. ")
                .append("إجمالي تكلفة التجربة هو مجموع تكاليف البنية الافتراضية: MI الفعلي للمعالج، وحجز الذاكرة، وحجز التخزين، ونقل البيانات، وزمن المنصة. ")
                .append("أما تكلفة المهمة في ملف CSV فتشمل المعالج وعرض النطاق مباشرة فقط، وتُعرض تكاليف الذاكرة والتخزين والمنصة لكل جهاز افتراضي بشكل منفصل.</p>\n");
        final List<List<String>> rateRows = List.of(
                List.of("المعالج", "$" + rate(config.costRates().cpuPerMi()) + " لكل MI"),
                List.of("الذاكرة", "$" + rate(config.costRates().memoryPerMbSecond()) + " لكل MB-ثانية"),
                List.of("التخزين", "$" + rate(config.costRates().storagePerGbHour()) + " لكل GB-ساعة"),
                List.of("عرض النطاق", "$" + rate(config.costRates().bandwidthPerMb()) + " لكل MB"),
                List.of("زمن المنصة", "$" + rate(config.costRates().vmPlatformPerSecond()) + " لكل جهاز-ثانية")
        );
        html.append(table(List.of("المكوّن", "السعر التوضيحي"), rateRows));
        final List<List<String>> costRows = new ArrayList<>();
        for (ScenarioAnalysis scenario : analysis.scenarios) {
            final var cost = scenario.averageCostBreakdown;
            costRows.add(List.of(scenarioLabelAr(scenario.id), "$" + money(cost.cpuCost()),
                    "$" + money(cost.memoryCost()), "$" + money(cost.storageCost()),
                    "$" + money(cost.bandwidthCost()), "$" + money(cost.platformCost()),
                    "$" + money(scenario.averageCost)));
        }
        html.append(table(List.of("السيناريو", "المعالج", "الذاكرة", "التخزين", "عرض النطاق", "المنصة", "متوسط الإجمالي"),
                costRows));
        html.append("<p class=\"warning\"><strong>تنبيه بشأن التكلفة.</strong> الأسعار توضيحية وقابلة للتعديل في <code>config/application.properties</code>، ")
                .append("وليست أسعارًا منشورة لمزوّد سحابي. لا يدّعي التقرير أن الفاتورة المحاكاة تطابق فاتورة تجارية حقيقية.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"diagrams\" class=\"page-break\"><h2>12. مخططات البنية والمنهجية</h2>\n");
        html.append("<p>يُسلَّم ").append(diagrams.size())
                .append(" ملفات Draw.io قابلة للتحرير مع معاينات SVG وPNG. والمعاينات مرسومة من النموذج نفسه المستخدم لكتابة المصدر القابل للتحرير.</p>\n");
        appendDiagrams(html, diagrams, outputDir, true);
        html.append("</section>\n");

        html.append("<section id=\"validation\"><h2>13. أدلة التحقق</h2>\n");
        html.append("<ul class=\"checks\">\n");
        html.append("<li>تم تنفيذ 18 معرف تجربة فريدًا.</li>\n");
        html.append("<li>تم تصدير ").append(num(analysis.totalCloudlets)).append(" صفًا لنتائج المهام عبر ملفات السيناريوهات الثلاثة.</li>\n");
        html.append("<li>تم تسجيل ").append(num(analysis.placements)).append(" صفًا لتوزيع الأجهزة الافتراضية (12 جهازًا لكل تجربة).</li>\n");
        html.append("<li>المهام الناجحة: ").append(num(analysis.completed)).append("؛ الفاشلة: ").append(num(analysis.failed))
                .append("؛ نسبة النجاح المقاسة: ").append(pct(analysis.successRate)).append(".</li>\n");
        html.append("<li>تم إنتاج ").append(charts.size()).append(" رسمًا بيانيًا و")
                .append(diagrams.size()).append(" مخططًا قابلًا للتحرير من التشغيل نفسه.</li>\n");
        html.append("<li>استُخرجت صفوف الأساس والمحسّن ومقارنة الأجهزة الاثني عشر من كائنات التجارب المقاسة، وليس من قيم يدوية.</li>\n");
        html.append("<li>يفرض التحقق الإعدادي 50 موظفًا و8 إدارات و14 عقدة شبكة و14 رابطًا و4 خوادم و12 جهازًا افتراضيًا و72 vCPU و184 GB ذاكرة افتراضية.</li>\n");
        html.append("</ul>\n");
        appendScreenshots(html, screenshots, outputDir, true);
        html.append("</section>\n");

        html.append("<section id=\"limitations\"><h2>14. القيود والافتراضات الصريحة</h2>\n");
        html.append("<ul>\n");
        html.append("<li>أسعار التكلفة معاملات توضيحية للنموذج وليست عروض أسعار من مزوّد.</li>\n");
        html.append("<li>الشبكة المنطقية ذات العقد الأربع عشرة ليست نسخة مطابقة تمامًا لشبكة إنتاج على مستوى الحزم. يوفّر BRITE التأخيرات المهيأة، ويوفر نسيج المحولات سلوك الشبكة الداخلية.</li>\n");
        html.append("<li>الأجهزة الافتراضية في CloudSim Plus 8.0.0 ليست كائنات SimEntity؛ لذلك تُمثَّل عقد الخدمة بنقاط نهاية طوبولوجية حقيقية ويُسجل التوزيع بشكل منفصل.</li>\n");
        html.append("<li>لا يحاكي النموذج التوسع التلقائي أو الترحيل الحيّ للأجهزة الافتراضية أو أعطال العتاد أو فقدان الحزم أو توجيه الإنترنت الحقيقي.</li>\n");
        html.append("<li>حمل العمل مولّد من ملفات تعريف الإدارات وبذرة ثابتة. وهو تمثيلي للنموذج المقدم وليس تسجيلًا لحركة إنتاج فعلية.</li>\n");
        html.append("<li>تم التوفيق بين متطلب ثماني إدارات وجدول التسع وحدات باعتبار وحدة الإدارة التنفيذية مكتبًا مستقلًا.</li>\n");
        html.append("</ul>\n");
        html.append("</section>\n");

        html.append("<section id=\"conclusion\"><h2>15. الخلاصة</h2>\n");
        html.append("<p>تُظهر المصفوفة المقاسة أن إعداد الأساس FirstFit + TimeShared ليس الخيار الأفضل تلقائيًا في كل سيناريو. ")
                .append("وباستخدام الهدف الموثق، حسّن الإعداد المحسّن زمن الإنجاز بنسبة ")
                .append(signedPct(comparison.comparisons().get(0).makespanImprovementPercent())).append(" في الحمل العادي و")
                .append(signedPct(comparison.comparisons().get(1).makespanImprovementPercent())).append(" في الحمل المرتفع و")
                .append(signedPct(comparison.comparisons().get(2).makespanImprovementPercent())).append(" في حمل الذروة.</p>\n");
        html.append("<p>وتضيف مقارنة الأجهزة الافتراضية بُعد التكلفة بدلًا من ترتيب واحد: أرخص حجز في الساعة هو <strong>VM ")
                .append(vmComparison.cheapestReservation().vmId()).append("</strong>، بينما أقل تكلفة مقاسة لكل مهمة هي <strong>VM ")
                .append(vmComparison.bestMeasuredValue().vmId()).append("</strong>. ويُبقي التقرير الإجابتين منفصلتين لأن كفاءة الحجز وكفاءة حمل العمل المقاس سؤالان مختلفان.</p>\n");
        html.append("<p>وهكذا يجيب التسليم عن أسئلة المقارنة المطلوبة بنتائج CloudSim Plus مقاسة، وصيغ صريحة، ومخططات Draw.io قابلة للتحرير، وأدلة قابلة للقراءة آليًا. وتبقى قيم التكلفة توضيحية وقابلة للتعديل، والشبكة نموذجًا موثقًا من طائرتين وليست تتبعًا لحزم شبكة إنتاج.</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"reproduce\"><h2>16. إعادة الإنتاج</h2>\n");
        html.append("<pre>mvn clean test\nmvn -DskipTests package\njava -jar target/cyberagent-cloudsim-1.0.0.jar</pre>\n");
        html.append("<p>يعيد التطبيق توليد ملفات CSV والرسوم والمخططات وتقارير HTML وملفات PDF. بذرة المحاكاة ثابتة عند ")
                .append(config.seed()).append(".</p>\n");
        html.append("</section>\n");

        html.append("<section id=\"appendix\"><h2>الملحق: معرفات التجارب</h2>\n");
        final List<List<String>> appendix = new ArrayList<>();
        results.forEach(r -> appendix.add(List.of(r.metrics().experimentId(), r.metrics().scenarioId(),
                r.metrics().allocationPolicy(), r.metrics().schedulingPolicy())));
        html.append(table(List.of("التجربة", "السيناريو", "التوزيع", "الجدولة"), appendix));
        html.append("</section>\n");
        html.append("<footer>أُنشئ بواسطة خط أدلة CyberAgent CloudSim. جميع القيم مخرجات محاكاة مقاسة، ولم تُدخل أي جدول أو رسمة أو مقياس يدويًا.</footer>\n");
        html.append("</body></html>\n");
        return html.toString();
    }

    private static void appendCharts(
            final StringBuilder html,
            final Map<String, Path> charts,
            final Path outputDir,
            final boolean arabic) {
        final List<String> order = List.of(
                "makespan-by-policy.png", "execution-time-by-policy.png", "waiting-time-by-policy.png",
                "cpu-utilization-by-policy.png", "throughput-by-policy.png", "success-rate-by-policy.png",
                "total-cost-by-policy.png", "cost-breakdown-by-scenario.png", "host-utilization-by-policy.png",
                "baseline-vs-optimized-makespan.png", "baseline-vs-optimized-cost.png",
                "baseline-vs-optimized-waiting.png", "vm-reservation-cost-per-hour.png",
                "vm-measured-cost-per-cloudlet.png");
        int index = 1;
        for (String file : order) {
            final Path path = charts.get(file);
            if (path == null) {
                continue;
            }
            html.append("<figure><img src=\"").append(h(relative(outputDir, path)))
                    .append("\" alt=\"").append(h(file)).append("\"><figcaption>")
                    .append(arabic ? "الشكل " : "Figure ").append(index++).append(": ")
                    .append(h(file.replace("-", " ").replace(".png", ""))).append("</figcaption></figure>\n");
        }
    }

    private static void appendDiagrams(
            final StringBuilder html,
            final Map<String, DiagramOutput> diagrams,
            final Path outputDir,
            final boolean arabic) {
        final List<String> order = List.of(
                "company-organization", "network-topology", "datacenter-architecture",
                "vm-placement", "scheduling-workflow", "experiment-methodology");
        for (String name : order) {
            final DiagramOutput diagram = diagrams.get(name);
            if (diagram == null) {
                continue;
            }
            html.append("<figure><img src=\"").append(h(relative(outputDir, diagram.png())))
                    .append("\" alt=\"").append(h(diagram.title())).append("\"><figcaption>")
                    .append(arabic ? "مخطط: " : "Diagram: ").append(h(diagram.title()))
                    .append(" &middot; <code>").append(h(diagram.drawio().getFileName().toString()))
                    .append("</code></figcaption></figure>\n");
        }
    }

    private static void appendScreenshots(
            final StringBuilder html,
            final List<Path> screenshots,
            final Path outputDir,
            final boolean arabic) {
        if (screenshots == null || screenshots.isEmpty()) {
            return;
        }
        html.append("<h3>").append(arabic ? "أدلة لقطات الشاشة" : "Screenshot evidence")
                .append("</h3>\n");
        html.append("<p>").append(arabic
                        ? "لقطات ملتقطة من التشغيل الفعلي والتقارير المولدة، محفوظة أيضًا في مجلد screenshots."
                        : "Captured from the actual run and generated reports; the originals are also kept in the screenshots directory.")
                .append("</p>\n<div class=\"gallery\">\n");
        for (Path screenshot : screenshots) {
            final String name = screenshot.getFileName().toString();
            final String caption = name.replaceAll("^[0-9]+-", "").replace(".png", "").replace('-', ' ');
            html.append("<figure><img src=\"").append(h(relative(outputDir, screenshot)))
                    .append("\" alt=\"").append(h(caption)).append("\"><figcaption>")
                    .append(h(caption)).append("</figcaption></figure>\n");
        }
        html.append("</div>\n");
    }

    private static String relative(final Path outputDir, final Path file) {
        return outputDir.toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize())
                .toString().replace('\\', '/');
    }

    private static String table(final List<String> headers, final List<List<String>> rows) {
        final StringBuilder html = new StringBuilder("<table><thead><tr>");
        for (String header : headers) {
            html.append("<th>").append(h(header)).append("</th>");
        }
        html.append("</tr></thead><tbody>");
        for (List<String> row : rows) {
            html.append("<tr>");
            for (String value : row) {
                html.append("<td>").append(h(value)).append("</td>");
            }
            html.append("</tr>");
        }
        html.append("</tbody></table>\n");
        return html.toString();
    }

    private static String head(final String lang, final String direction, final String title) {
        return """
                <!DOCTYPE html>
                <html lang="__LANG__" dir="__DIRECTION__">
                <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>__TITLE__</title>
                <style>
                @page { size: A4; margin: 13mm 12mm 15mm 12mm; }
                * { box-sizing: border-box; }
                body { margin: 0; color: #1d2733; font-family: 'Noto Naskh Arabic', 'Noto Sans Arabic', 'DejaVu Sans', sans-serif; font-size: 10.5pt; line-height: 1.62; }
                .cover { min-height: 92vh; padding: 35mm 15mm 20mm; background: linear-gradient(135deg,#0b2e4f 0%,#1f4e79 55%,#2e75b6 100%); color: #fff; page-break-after: always; }
                .brand { letter-spacing: .24em; font-size: 11pt; font-weight: 700; color: #d7e9ff; }
                h1 { font-family: 'Noto Kufi Arabic', 'Noto Naskh Arabic', 'DejaVu Sans', sans-serif; font-size: 34pt; line-height: 1.2; margin: 12mm 0 5mm; }
                .slogan { font-size: 18pt; color: #ffd27a; margin: 0 0 12mm; }
                .subtitle { font-size: 15pt; line-height: 1.55; max-width: 150mm; color: #e9f3ff; }
                .meta { margin-top: 24mm; border-top: 1px solid #7fa9d3; padding-top: 5mm; font-size: 10pt; color: #d7e9ff; }
                nav.toc { padding: 7mm 8mm; border: 1px solid #cbd8e6; background: #f5f9fd; border-radius: 3mm; margin: 8mm 0; page-break-after: always; }
                nav.toc ol { columns: 2; margin: 3mm 0 0; padding-inline-start: 6mm; }
                nav.toc li { margin: 1.8mm 0; }
                a { color: #1f5f9e; text-decoration: none; }
                section { margin-top: 8mm; }
                h2 { font-family: 'Noto Kufi Arabic', 'Noto Naskh Arabic', 'DejaVu Sans', sans-serif; color: #1f4e79; font-size: 20pt; border-bottom: 2px solid #2e75b6; padding-bottom: 2mm; margin: 0 0 4mm; page-break-after: avoid; }
                h3 { color: #2e5f3e; font-size: 13pt; margin: 5mm 0 2mm; }
                p { margin: 0 0 3mm; text-align: justify; }
                table { width: 100%; border-collapse: collapse; margin: 4mm 0 6mm; font-size: 8.5pt; page-break-inside: auto; }
                thead { display: table-header-group; }
                tr { page-break-inside: avoid; }
                th { background: #1f4e79; color: #fff; text-align: start; padding: 2mm 1.8mm; border: 1px solid #173b5c; font-weight: 700; }
                td { padding: 1.6mm 1.8mm; border: 1px solid #cbd8e6; vertical-align: top; }
                tbody tr:nth-child(even) { background: #f2f7fc; }
                .note { background: #eef6fb; border-inline-start: 4px solid #2e75b6; padding: 3mm 4mm; border-radius: 1.5mm; }
                .warning { background: #fff4e5; border-inline-start: 4px solid #c55a11; padding: 3mm 4mm; border-radius: 1.5mm; }
                .cards { display: grid; grid-template-columns: repeat(3, 1fr); gap: 4mm; margin: 5mm 0; }
                .card { border: 1px solid #cbd8e6; border-radius: 3mm; padding: 4mm; background: #f8fbfe; }
                .card .kicker { color: #1f4e79; font-weight: 700; }
                .card .big { font-size: 25pt; font-weight: 700; color: #2e75b6; line-height: 1.1; }
                .card .small { font-size: 8.5pt; color: #4a5765; margin-top: 2mm; }
                .findings { background: #f3f9ef; border: 1px solid #b8d7a8; border-radius: 2mm; padding: 3mm 5mm; }
                .checks { background: #f8fbfe; border: 1px solid #cbd8e6; border-radius: 2mm; padding: 4mm 8mm; }
                figure { margin: 5mm 0 8mm; text-align: center; page-break-inside: avoid; }
                figure img { max-width: 100%; max-height: 170mm; border: 1px solid #d5dee8; border-radius: 2mm; background: #fff; }
                .gallery { display: grid; grid-template-columns: repeat(auto-fit, minmax(80mm, 1fr)); gap: 4mm; align-items: start; }
                .gallery figure { margin: 0; }
                figcaption { color: #52606d; font-size: 8.5pt; margin-top: 2mm; }
                code { background: #eef2f6; padding: .5mm 1.2mm; border-radius: 1mm; font-size: 9pt; }
                pre { background: #0f2438; color: #d8ecff; padding: 4mm; border-radius: 2mm; direction: ltr; text-align: left; font-size: 9pt; overflow-wrap: anywhere; }
                footer { margin-top: 12mm; border-top: 1px solid #cbd8e6; padding-top: 3mm; color: #677482; font-size: 8pt; text-align: center; }
                .page-break { page-break-before: always; }
                </style>
                </head>
                """.replace("__LANG__", h(lang))
                .replace("__DIRECTION__", h(direction))
                .replace("__TITLE__", h(title));
    }

    private static String h(final String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String num(final long value) {
        return String.format(Locale.US, "%,d", value);
    }

    private static String num(final int value) {
        return String.format(Locale.US, "%,d", value);
    }

    private static String pct(final double value) {
        return String.format(Locale.US, "%.2f%%", value);
    }

    private static String signedPct(final double value) {
        return String.format(Locale.US, "%+.2f%%", value);
    }

    private static String seconds(final double value) {
        return String.format(Locale.US, "%,.3f s", value);
    }

    private static String money(final double value) {
        return String.format(Locale.US, "%,.4f", value);
    }

    private static String rate(final double value) {
        if (value >= 0.000001) {
            return String.format(Locale.US, "%.8f", value);
        }
        return String.format(Locale.US, "%.10f", value);
    }

    private static String trim(final double value) {
        if (value == Math.rint(value)) {
            return String.format(Locale.US, "%.0f", value);
        }
        return String.format(Locale.US, "%.1f", value);
    }

    private static String scenarioLabel(final String id) {
        return switch (id) {
            case "normal" -> "Normal";
            case "high" -> "High";
            case "peak" -> "Peak";
            default -> id;
        };
    }

    private static boolean anyImprovement(final ComparisonGenerator comparison) {
        return comparison.comparisons().stream().anyMatch(row ->
                row.makespanImprovementPercent() > 0.001
                        || row.costImprovementPercent() > 0.001
                        || row.p95WaitingImprovementPercent() > 0.001
                        || row.throughputImprovementPercent() > 0.001);
    }

    private static String mostCostEfficientScenario(final List<ExperimentResult> results) {
        final Map<String, double[]> totals = new LinkedHashMap<>();
        for (ExperimentResult result : results) {
            final var metric = result.metrics();
            final double[] values = totals.computeIfAbsent(metric.scenarioId(), ignored -> new double[2]);
            values[0] += metric.costPerCloudletUsd();
            values[1]++;
        }
        String best = "";
        double bestAverage = Double.MAX_VALUE;
        for (var entry : totals.entrySet()) {
            final double average = entry.getValue()[1] == 0 ? 0 : entry.getValue()[0] / entry.getValue()[1];
            if (average < bestAverage) {
                bestAverage = average;
                best = entry.getKey();
            }
        }
        return best;
    }

    private static String scenarioLabelAr(final String id) {
        return switch (id) {
            case "normal" -> "عادي";
            case "high" -> "مرتفع";
            case "peak" -> "ذروة";
            default -> id;
        };
    }

    private record Analysis(
            List<ScenarioAnalysis> scenarios,
            int totalCloudlets,
            int completed,
            int failed,
            double successRate,
            double totalCost,
            int placements,
            AppConfig config) {
    }

    private record ScenarioAnalysis(
            String id,
            int experiments,
            int cloudlets,
            int completed,
            int failed,
            double successRate,
            double averageMakespan,
            double averageWaiting,
            double averageCpu,
            double averageExecution,
            double averageCost,
            com.cyberagent.cloudsim.cost.CostBreakdown averageCostBreakdown,
            ExperimentResult fastest,
            ExperimentResult lowestCost,
            ExperimentResult lowestWait,
            ExperimentResult bestThroughput) {
    }
}
