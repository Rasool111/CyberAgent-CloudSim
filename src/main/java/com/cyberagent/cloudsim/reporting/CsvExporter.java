package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.company.Company;
import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.cost.VmCost;
import com.cyberagent.cloudsim.metrics.CloudletResult;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.metrics.HostUtilization;
import com.cyberagent.cloudsim.metrics.VmPlacement;
import com.cyberagent.cloudsim.network.NetworkTopologyModel;
import com.cyberagent.cloudsim.util.CsvUtils;
import com.cyberagent.cloudsim.workloads.WorkloadScenario;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Exports only measured simulation data; no synthetic placeholder rows are written. */
public final class CsvExporter {
    private static final List<String> CLOUDLET_HEADERS = List.of(
            "CloudletId", "VMId", "HostId", "StartTime", "FinishTime", "ExecutionTime", "Cost", "Status",
            "ExperimentId", "Scenario", "Department", "TaskType", "WaitingTime",
            "AllocationPolicy", "SchedulingPolicy", "CPUUtilization", "CostSemantics");

    private final AppConfig config;
    private final Path resultsDir;

    public CsvExporter(final AppConfig config, final Path resultsDir) {
        this.config = config;
        this.resultsDir = resultsDir;
    }

    public void exportAll(
            final List<ExperimentResult> results,
            final Company company,
            final Map<String, WorkloadScenario> scenarios) throws IOException {
        Files.createDirectories(resultsDir);
        Files.createDirectories(resultsDir.resolve("experiments"));
        exportScenarioCloudletFiles(results);
        exportPerformanceComparison(results);
        exportCostComparison(results);
        exportVmCosts(results);
        exportHostUtilization(results);
        exportVmPlacement(results);
        exportCompany(company);
        exportInventory();
        exportNetwork();
        exportWorkloadDistribution(scenarios);
        exportExperiments(results);
        exportReadme();
    }

    private void exportScenarioCloudletFiles(final List<ExperimentResult> results) throws IOException {
        for (String scenario : List.of("normal", "high", "peak")) {
            final List<List<?>> rows = new ArrayList<>();
            results.stream()
                    .filter(r -> r.definition().scenarioId().equals(scenario))
                    .flatMap(r -> r.cloudlets().stream())
                    .sorted(Comparator.comparing(CloudletResult::experimentId)
                            .thenComparingLong(CloudletResult::cloudletId))
                    .forEach(c -> rows.add(cloudletRow(c)));
            CsvUtils.writeRows(resultsDir.resolve(scenario + "-load.csv"), CLOUDLET_HEADERS, rows);
        }
        final List<List<?>> allRows = new ArrayList<>();
        results.stream()
                .flatMap(r -> r.cloudlets().stream())
                .sorted(Comparator.comparing(CloudletResult::experimentId)
                        .thenComparingLong(CloudletResult::cloudletId))
                .forEach(c -> allRows.add(cloudletRow(c)));
        CsvUtils.writeRows(resultsDir.resolve("all-cloudlet-results.csv"), CLOUDLET_HEADERS, allRows);
    }

    private List<?> cloudletRow(final CloudletResult c) {
        return List.of(
                c.cloudletId(), c.vmId(), c.hostId(),
                fmt(c.startTime(), 6), fmt(c.finishTime(), 6), fmt(c.executionTime(), 6),
                fmt(c.cost(), 9), c.status(), c.experimentId(), c.scenarioId(),
                c.departmentId(), c.taskType(), fmt(c.waitingTime(), 6),
                c.allocationPolicy(), c.schedulingPolicy(), fmt(c.cpuUtilizationPercent(), 4),
                "DIRECT_CPU_BANDWIDTH_USD");
    }

    private void exportPerformanceComparison(final List<ExperimentResult> results) throws IOException {
        final List<String> headers = List.of(
                "ExperimentId", "Scenario", "AllocationPolicy", "SchedulingPolicy",
                "TotalCloudlets", "Completed", "Failed", "SuccessRatePercent",
                "MakespanSeconds", "ThroughputPerSecond", "ThroughputPerHour",
                "TotalExecutionSeconds", "AverageExecutionSeconds",
                "TotalWaitingSeconds", "AverageWaitingSeconds", "P95WaitingSeconds",
                "CPUUtilizationPercent", "TotalCostUSD", "CostPerCloudletUSD",
                "TotalInputMB", "TotalOutputMB", "BrokerNetworkDelayMs");
        final List<List<?>> rows = new ArrayList<>();
        for (ExperimentResult r : results) {
            final var m = r.metrics();
            rows.add(List.of(
                    m.experimentId(), m.scenarioId(), m.allocationPolicy(), m.schedulingPolicy(),
                    m.totalCloudlets(), m.completedCloudlets(), m.failedCloudlets(),
                    fmt(m.successRatePercent(), 4), fmt(m.makespanSeconds(), 6),
                    fmt(m.throughputPerSecond(), 6), fmt(m.throughputPerHour(), 4),
                    fmt(m.totalExecutionSeconds(), 6), fmt(m.averageExecutionSeconds(), 6),
                    fmt(m.totalWaitingSeconds(), 6), fmt(m.averageWaitingSeconds(), 6),
                    fmt(m.p95WaitingSeconds(), 6), fmt(m.cpuUtilizationPercent(), 4),
                    fmt(m.totalCostUsd(), 9), fmt(m.costPerCloudletUsd(), 9),
                    m.totalInputMb(), m.totalOutputMb(), fmt(m.brokerNetworkDelayMs(), 6)));
        }
        CsvUtils.writeRows(resultsDir.resolve("performance-comparison.csv"), headers, rows);
    }

    private void exportCostComparison(final List<ExperimentResult> results) throws IOException {
        final List<String> headers = List.of(
                "ExperimentId", "Scenario", "AllocationPolicy", "SchedulingPolicy",
                "CPUUSD", "MemoryUSD", "StorageUSD", "BandwidthUSD", "PlatformUSD",
                "TotalUSD", "CostPerCloudletUSD", "CostPer1000CloudletsUSD");
        final List<List<?>> rows = new ArrayList<>();
        for (ExperimentResult r : results) {
            final var c = r.costBreakdown();
            rows.add(List.of(
                    r.metrics().experimentId(), r.metrics().scenarioId(),
                    r.metrics().allocationPolicy(), r.metrics().schedulingPolicy(),
                    fmt(c.cpuCost(), 9), fmt(c.memoryCost(), 9), fmt(c.storageCost(), 9),
                    fmt(c.bandwidthCost(), 9), fmt(c.platformCost(), 9),
                    fmt(c.total(), 9), fmt(r.metrics().costPerCloudletUsd(), 9),
                    fmt(r.metrics().costPerCloudletUsd() * 1000, 9)));
        }
        CsvUtils.writeRows(resultsDir.resolve("cost-comparison.csv"), headers, rows);
    }

    private void exportVmCosts(final List<ExperimentResult> results) throws IOException {
        final List<String> headers = List.of(
                "ExperimentId", "Scenario", "AllocationPolicy", "SchedulingPolicy",
                "VMId", "VMName", "VMRole", "HostId", "Cloudlets",
                "CPUUSD", "MemoryUSD", "StorageUSD", "BandwidthUSD", "PlatformUSD", "TotalUSD");
        final List<List<?>> rows = new ArrayList<>();
        for (ExperimentResult r : results) {
            for (VmCost c : r.vmCosts().values().stream()
                    .sorted(Comparator.comparingInt(VmCost::vmId)).toList()) {
                rows.add(List.of(
                        r.metrics().experimentId(), r.metrics().scenarioId(),
                        r.metrics().allocationPolicy(), r.metrics().schedulingPolicy(),
                        c.vmId(), c.vmName(), c.role(), c.hostId(), c.cloudlets(),
                        fmt(c.cpuCost(), 9), fmt(c.memoryCost(), 9), fmt(c.storageCost(), 9),
                        fmt(c.bandwidthCost(), 9), fmt(c.platformCost(), 9), fmt(c.totalCost(), 9)));
            }
        }
        CsvUtils.writeRows(resultsDir.resolve("cost-per-vm.csv"), headers, rows);
    }

    private void exportHostUtilization(final List<ExperimentResult> results) throws IOException {
        final List<String> headers = List.of(
                "ExperimentId", "Scenario", "AllocationPolicy", "SchedulingPolicy",
                "HostId", "VMs", "CPUUtilizationPercent", "RAMUtilizationPercent",
                "BandwidthUtilizationPercent", "PEUtilizationPercent", "TotalMIPS", "AverageUsedMIPS");
        final List<List<?>> rows = new ArrayList<>();
        for (ExperimentResult r : results) {
            for (HostUtilization h : r.hostUtilizations()) {
                rows.add(List.of(
                        h.experimentId(), h.scenarioId(), h.allocationPolicy(), h.schedulingPolicy(),
                        h.hostId(), h.vmCount(), fmt(h.cpuUtilizationPercent(), 4),
                        fmt(h.ramUtilizationPercent(), 4), fmt(h.bandwidthUtilizationPercent(), 4),
                        fmt(h.peUtilizationPercent(), 4), fmt(h.totalMips(), 2), fmt(h.usedMips(), 4)));
            }
        }
        CsvUtils.writeRows(resultsDir.resolve("host-utilization.csv"), headers, rows);
    }

    private void exportVmPlacement(final List<ExperimentResult> results) throws IOException {
        final List<String> headers = List.of(
                "ExperimentId", "Scenario", "AllocationPolicy", "SchedulingPolicy",
                "VMId", "VMName", "VMRole", "HostId", "PEs", "RAM_MB", "TotalMIPS");
        final List<List<?>> rows = new ArrayList<>();
        for (ExperimentResult r : results) {
            for (VmPlacement p : r.vmPlacements()) {
                rows.add(List.of(
                        p.experimentId(), p.scenarioId(), p.allocationPolicy(), p.schedulingPolicy(),
                        p.vmId(), p.vmName(), p.vmRole(), p.hostId(), p.pes(), p.ramMb(),
                        fmt(p.mips(), 2)));
            }
        }
        CsvUtils.writeRows(resultsDir.resolve("vm-placement.csv"), headers, rows);
    }

    private void exportCompany(final Company company) throws IOException {
        final List<List<?>> departments = new ArrayList<>();
        for (var unit : company.organizationalUnits()) {
            departments.add(List.of(
                    unit.id(), unit.name(), unit.isDepartment() ? "DEPARTMENT" : "EXECUTIVE_OFFICE",
                    unit.employeeCount(), unit.configuration().responsibilities(),
                    unit.configuration().servicesUsed(), unit.configuration().workloadProfile()));
        }
        CsvUtils.writeRows(resultsDir.resolve("departments.csv"),
                List.of("UnitId", "Name", "UnitType", "Employees", "Responsibilities", "ServicesUsed", "WorkloadProfile"),
                departments);

        final List<List<?>> employees = new ArrayList<>();
        company.employees().forEach(e -> employees.add(List.of(
                e.id(), e.employeeCode(), e.displayName(), e.organizationalUnitId(), e.role())));
        CsvUtils.writeRows(resultsDir.resolve("employees.csv"),
                List.of("EmployeeId", "EmployeeCode", "DisplayName", "UnitId", "Role"), employees);
    }

    private void exportInventory() throws IOException {
        final List<List<?>> hosts = new ArrayList<>();
        for (int i = 0; i < config.host().count(); i++) {
            hosts.add(List.of(i, config.host().pes(), config.host().mipsPerPe(),
                    config.host().ramMb(), config.host().storageMb(), config.host().bwMbps(),
                    config.host().totalMipsPerHost()));
        }
        CsvUtils.writeRows(resultsDir.resolve("host-inventory.csv"),
                List.of("HostId", "PEs", "MIPSPerPE", "RAM_MB", "Storage_MB", "Bandwidth_Mbps", "TotalMIPS"),
                hosts);

        final List<List<?>> vms = new ArrayList<>();
        config.vms().forEach(v -> vms.add(List.of(
                v.vmId(), v.name(), v.role(), v.pes(), v.mipsPerPe(), v.totalMips(),
                v.ramMb(), v.storageMb(), v.bwMbps(), v.description())));
        CsvUtils.writeRows(resultsDir.resolve("vm-inventory.csv"),
                List.of("VMId", "Name", "Role", "vCPUs", "MIPSPerPE", "TotalMIPS", "RAM_MB", "Storage_MB", "Bandwidth_Mbps", "Description"),
                vms);
    }

    private void exportNetwork() throws IOException {
        final List<List<?>> rows = new ArrayList<>();
        final NetworkTopologyModel model = new NetworkTopologyModel(config);
        for (var link : model.links()) {
            rows.add(List.of(link.source(), link.target(), link.bandwidthMbps(), link.delayMs(),
                    link.securityBoundary(), fmt(model.shortestPathDelayMs(link.source(), link.target()), 4)));
        }
        CsvUtils.writeRows(resultsDir.resolve("network-topology.csv"),
                List.of("Source", "Target", "BandwidthMbps", "DelayMs", "SecurityBoundary", "ConfiguredPathDelayMs"),
                rows);
    }

    private void exportWorkloadDistribution(final Map<String, WorkloadScenario> scenarios) throws IOException {
        final List<List<?>> rows = new ArrayList<>();
        for (String id : List.of("normal", "high", "peak")) {
            final WorkloadScenario scenario = scenarios.get(id);
            for (var entry : scenario.requests().stream()
                    .collect(Collectors.groupingBy(r -> r.departmentId() + "|" + r.taskType(),
                            LinkedHashMap::new, Collectors.toList()))
                    .entrySet()) {
                final String[] parts = entry.getKey().split("\\|");
                final var requests = entry.getValue();
                rows.add(List.of(
                        id, parts[0], parts[1], requests.size(),
                        requests.stream().mapToLong(r -> r.lengthMi()).sum(),
                        fmt(requests.stream().mapToLong(r -> r.lengthMi()).average().orElse(0), 4),
                        requests.stream().mapToLong(r -> r.inputMb()).sum(),
                        requests.stream().mapToLong(r -> r.outputMb()).sum()));
            }
        }
        CsvUtils.writeRows(resultsDir.resolve("workload-distribution.csv"),
                List.of("Scenario", "Department", "TaskType", "Requests", "TotalMI", "AverageMI", "InputMB", "OutputMB"),
                rows);
    }

    private void exportExperiments(final List<ExperimentResult> results) throws IOException {
        for (ExperimentResult r : results) {
            final Path dir = resultsDir.resolve("experiments").resolve(r.metrics().experimentId());
            Files.createDirectories(dir);
            final List<List<?>> rows = new ArrayList<>();
            r.cloudlets().forEach(c -> rows.add(cloudletRow(c)));
            CsvUtils.writeRows(dir.resolve("cloudlets.csv"), CLOUDLET_HEADERS, rows);

            final String summary = """
                    Experiment: %s
                    Scenario: %s
                    Allocation policy: %s
                    Scheduling policy: %s
                    Cloudlets: %d total, %d completed, %d failed
                    Makespan seconds: %s
                    Average execution seconds: %s
                    Average waiting seconds: %s
                    CPU utilization percent: %s
                    Total cost USD: %s
                    Broker-to-datacenter network delay ms: %s
                    """.formatted(
                    r.metrics().experimentId(), r.metrics().scenarioId(),
                    r.metrics().allocationPolicy(), r.metrics().schedulingPolicy(),
                    r.metrics().totalCloudlets(), r.metrics().completedCloudlets(), r.metrics().failedCloudlets(),
                    fmt(r.metrics().makespanSeconds(), 6), fmt(r.metrics().averageExecutionSeconds(), 6),
                    fmt(r.metrics().averageWaitingSeconds(), 6), fmt(r.metrics().cpuUtilizationPercent(), 4),
                    fmt(r.metrics().totalCostUsd(), 9), fmt(r.metrics().brokerNetworkDelayMs(), 6));
            Files.writeString(dir.resolve("run.log"), summary, StandardCharsets.UTF_8);
        }
    }

    private void exportReadme() throws IOException {
        final String text = """
                # Generated CSV results

                All files in this directory are generated from actual CloudSim Plus 8.0.0 runs.
                No rows are hand-written.

                | File | Contents |
                |---|---|
                | normal-load.csv | All cloudlet rows for the six normal-load experiments |
                | high-load.csv | All cloudlet rows for the six high-load experiments |
                | peak-load.csv | All cloudlet rows for the six peak-load experiments |
                | all-cloudlet-results.csv | Every cloudlet row across all 18 experiments |
                | performance-comparison.csv | One summary row per experiment |
                | cost-comparison.csv | Cost breakdown and cost per cloudlet |
                | cost-per-vm.csv | Cost attributed to each VM in each experiment |
                | host-utilization.csv | CPU, RAM, bandwidth and PE utilization per host |
                | vm-placement.csv | VM-to-host placement by experiment |
                | workload-distribution.csv | Department/task counts and MI per scenario |
                | baseline-vs-optimized.csv | Fixed baseline versus measured best per scenario |
                | vm-configuration-comparison.csv | 12-VM measured costs, reservation cost/hour and rankings |
                | network-topology.csv | Validated 14-node topology and link values |
                | host-inventory.csv / vm-inventory.csv | Physical and virtual resource inventory |
                | departments.csv / employees.csv | Company model |
                | experiments/<ID>/cloudlets.csv | Per-experiment result file |
                | experiments/<ID>/run.log | Per-experiment measured summary |

                Cost rates are illustrative and configurable in `config/application.properties`.
                They are not claimed to be a cloud provider's published prices.
                Per-cloudlet `Cost` is direct CPU (total MI) plus bandwidth and is labelled
                `CostSemantics=DIRECT_CPU_BANDWIDTH_USD`; memory, storage and platform are
                reported at VM level in `cost-per-vm.csv` and are never double counted.
                """;
        Files.writeString(resultsDir.resolve("README.md"), text, StandardCharsets.UTF_8);
    }

    private static String fmt(final double value, final int decimals) {
        return String.format(Locale.US, "%." + decimals + "f", value);
    }
}
