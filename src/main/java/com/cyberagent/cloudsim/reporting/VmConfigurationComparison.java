package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.VmConfig;
import com.cyberagent.cloudsim.cost.VmCost;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.util.CsvUtils;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Compares the 12 configured VM types using only measured per-VM costs from the
 * 18 experiments plus configured capacity rates. It does not create new
 * workload measurements and does not claim that the illustrative rates are
 * provider prices.
 */
public final class VmConfigurationComparison {
    public record VmComparisonRow(
            int vmId,
            String name,
            String role,
            int vCpus,
            long mipsPerPe,
            double totalMips,
            long ramMb,
            long storageMb,
            long bandwidthMbps,
            int experiments,
            long measuredCloudlets,
            double measuredCpuUsd,
            double measuredMemoryUsd,
            double measuredStorageUsd,
            double measuredBandwidthUsd,
            double measuredPlatformUsd,
            double measuredTotalUsd,
            double averageMeasuredCostPerCloudletUsd,
            double averageExecutionSeconds,
            double averageWaitingSeconds,
            double measuredCloudletsPerUsd,
            double reservationCostPerHourUsd,
            int reservationCostRank,
            int measuredValueRank) {
        public boolean cheapestReservation() {
            return reservationCostRank == 1;
        }

        public boolean bestMeasuredValue() {
            return measuredValueRank == 1;
        }
    }

    private final List<VmComparisonRow> rows;

    private VmConfigurationComparison(final List<VmComparisonRow> rows) {
        this.rows = List.copyOf(rows);
    }

    public static VmConfigurationComparison from(
            final AppConfig config,
            final List<ExperimentResult> results) {
        if (results == null || results.isEmpty()) {
            throw new IllegalArgumentException("VM comparison requires measured experiment results");
        }
        final Map<Integer, Aggregate> aggregates = new LinkedHashMap<>();
        for (VmConfig vm : config.vms()) {
            aggregates.put(vm.vmId(), new Aggregate());
        }
        for (ExperimentResult result : results) {
            for (VmCost cost : result.vmCosts().values()) {
                aggregates.computeIfAbsent(cost.vmId(), ignored -> new Aggregate()).add(cost);
            }
            for (var cloudlet : result.cloudlets()) {
                aggregates.computeIfAbsent((int) cloudlet.vmId(), ignored -> new Aggregate())
                        .addCloudlet(cloudlet.executionTime(), cloudlet.waitingTime());
            }
        }

        final List<VmComparisonRow> unsorted = new ArrayList<>();
        for (VmConfig vm : config.vms()) {
            final Aggregate aggregate = aggregates.get(vm.vmId());
            final double averageCostPerCloudlet = aggregate.cloudlets == 0
                    ? 0
                    : aggregate.totalCost / aggregate.cloudlets;
            final double averageExecution = aggregate.cloudlets == 0
                    ? 0
                    : aggregate.executionSeconds / aggregate.cloudlets;
            final double averageWaiting = aggregate.cloudlets == 0
                    ? 0
                    : aggregate.waitingSeconds / aggregate.cloudlets;
            final double cloudletsPerUsd = aggregate.totalCost == 0
                    ? 0
                    : aggregate.cloudlets / aggregate.totalCost;
            final double reservationPerHour = reservationCostPerHour(config, vm);
            unsorted.add(new VmComparisonRow(
                    vm.vmId(), vm.name(), vm.role(), vm.pes(), vm.mipsPerPe(), vm.totalMips(),
                    vm.ramMb(), vm.storageMb(), vm.bwMbps(), aggregate.experiments,
                    aggregate.cloudlets, aggregate.cpuCost, aggregate.memoryCost,
                    aggregate.storageCost, aggregate.bandwidthCost, aggregate.platformCost,
                    aggregate.totalCost, averageCostPerCloudlet, averageExecution, averageWaiting,
                    cloudletsPerUsd, reservationPerHour, 0, 0));
        }

        final List<Integer> reservationOrder = unsorted.stream()
                .sorted(Comparator.comparingDouble(VmComparisonRow::reservationCostPerHourUsd)
                        .thenComparingInt(VmComparisonRow::vmId))
                .map(VmComparisonRow::vmId).toList();
        final List<Integer> valueOrder = unsorted.stream()
                .sorted(Comparator.comparingDouble(VmComparisonRow::averageMeasuredCostPerCloudletUsd)
                        .thenComparingInt(VmComparisonRow::vmId))
                .map(VmComparisonRow::vmId).toList();
        final List<VmComparisonRow> ranked = new ArrayList<>();
        for (VmComparisonRow row : unsorted) {
            ranked.add(new VmComparisonRow(
                    row.vmId(), row.name(), row.role(), row.vCpus(), row.mipsPerPe(), row.totalMips(),
                    row.ramMb(), row.storageMb(), row.bandwidthMbps(), row.experiments(),
                    row.measuredCloudlets(), row.measuredCpuUsd(), row.measuredMemoryUsd(),
                    row.measuredStorageUsd(), row.measuredBandwidthUsd(), row.measuredPlatformUsd(),
                    row.measuredTotalUsd(), row.averageMeasuredCostPerCloudletUsd(),
                    row.averageExecutionSeconds(), row.averageWaitingSeconds(), row.measuredCloudletsPerUsd(),
                    row.reservationCostPerHourUsd(), reservationOrder.indexOf(row.vmId()) + 1,
                    valueOrder.indexOf(row.vmId()) + 1));
        }
        return new VmConfigurationComparison(ranked);
    }

    public List<VmComparisonRow> rows() {
        return rows;
    }

    public VmComparisonRow cheapestReservation() {
        return rows.stream().filter(VmComparisonRow::cheapestReservation).findFirst().orElseThrow();
    }

    public VmComparisonRow bestMeasuredValue() {
        return rows.stream().filter(VmComparisonRow::bestMeasuredValue).findFirst().orElseThrow();
    }

    public void writeCsv(final Path path) throws IOException {
        final List<List<?>> csvRows = new ArrayList<>();
        for (VmComparisonRow row : rows) {
            csvRows.add(List.of(
                    row.vmId(), row.name(), row.role(), row.vCpus(), row.mipsPerPe(),
                    fmt(row.totalMips()), row.ramMb(), row.storageMb(), row.bandwidthMbps(),
                    row.experiments(), row.measuredCloudlets(),
                    fmt(row.measuredCpuUsd()), fmt(row.measuredMemoryUsd()), fmt(row.measuredStorageUsd()),
                    fmt(row.measuredBandwidthUsd()), fmt(row.measuredPlatformUsd()),
                    fmt(row.measuredTotalUsd()), fmt(row.averageMeasuredCostPerCloudletUsd()),
                    fmt(row.reservationCostPerHourUsd()), row.reservationCostRank(), row.measuredValueRank(),
                    fmt(row.averageExecutionSeconds()), fmt(row.averageWaitingSeconds()),
                    fmt(row.measuredCloudletsPerUsd())));
        }
        CsvUtils.writeRows(path, List.of(
                "VMId", "VMName", "VMRole", "vCPUs", "MIPSPerPE", "TotalMIPS", "RAM_MB", "Storage_MB",
                "Bandwidth_Mbps", "Experiments", "MeasuredCloudlets",
                "MeasuredCPUUSD", "MeasuredMemoryUSD", "MeasuredStorageUSD",
                "MeasuredBandwidthUSD", "MeasuredPlatformUSD", "MeasuredTotalUSD",
                "AverageMeasuredCostPerCloudletUSD", "ReservationCostPerHourUSD",
                "ReservationCostRank", "MeasuredValueRank", "AverageExecutionSeconds",
                "AverageWaitingSeconds", "MeasuredCloudletsPerUSD"), csvRows);
    }

    private static double reservationCostPerHour(final AppConfig config, final VmConfig vm) {
        final var rates = config.costRates();
        final double cpuCapacityHour = vm.totalMips() * rates.cpuPerMi() * 3600.0;
        final double memoryHour = vm.ramMb() * rates.memoryPerMbSecond() * 3600.0;
        final double storageHour = (vm.storageMb() / 1024.0) * rates.storagePerGbHour();
        final double platformHour = rates.vmPlatformPerSecond() * 3600.0;
        return cpuCapacityHour + memoryHour + storageHour + platformHour;
    }

    private static String fmt(final double value) {
        return String.format(Locale.US, "%.9f", value);
    }

    private static final class Aggregate {
        private int experiments;
        private long cloudlets;
        private double cpuCost;
        private double memoryCost;
        private double storageCost;
        private double bandwidthCost;
        private double platformCost;
        private double totalCost;
        private double executionSeconds;
        private double waitingSeconds;

        private void addCloudlet(final double execution, final double waiting) {
            executionSeconds += execution;
            waitingSeconds += waiting;
        }

        private void add(final VmCost cost) {
            experiments++;
            cloudlets += cost.cloudlets();
            cpuCost += cost.cpuCost();
            memoryCost += cost.memoryCost();
            storageCost += cost.storageCost();
            bandwidthCost += cost.bandwidthCost();
            platformCost += cost.platformCost();
            totalCost += cost.totalCost();
        }
    }
}
