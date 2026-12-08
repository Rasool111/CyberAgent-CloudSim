package com.cyberagent.cloudsim.metrics;

import com.cyberagent.cloudsim.config.HostConfig;
import com.cyberagent.cloudsim.config.VmConfig;
import com.cyberagent.cloudsim.cost.CostBreakdown;
import com.cyberagent.cloudsim.cost.CostCalculator;
import com.cyberagent.cloudsim.cost.VmCost;
import com.cyberagent.cloudsim.datacenter.VmCatalog;
import com.cyberagent.cloudsim.workloads.WorkloadScenario;
import com.cyberagent.cloudsim.workloads.WorkloadSpec;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.vms.network.NetworkVm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MetricsCalculator {
    private final CostCalculator costCalculator;

    public MetricsCalculator(final CostCalculator costCalculator) {
        this.costCalculator = costCalculator;
    }

    public ExperimentResult calculate(
            final ExperimentDefinition definition,
            final WorkloadScenario scenario,
            final List<Cloudlet> cloudlets,
            final List<NetworkVm> vms,
            final VmCatalog catalog,
            final HostConfig hostConfig,
            final double brokerNetworkDelayMs,
            final Map<Integer, Long> hostByVm) {
        final double makespan = cloudlets.stream()
                .filter(Cloudlet::isFinished)
                .mapToDouble(Cloudlet::getFinishTime)
                .max()
                .orElse(0);

        final Map<Long, WorkloadSpec> specs = new HashMap<>();
        scenario.requests().forEach(spec -> specs.put(spec.id(), spec));

        final List<CloudletResult> results = new ArrayList<>();
        final List<VmPlacement> placements = new ArrayList<>();
        final List<HostUtilization> hostUtilizations;

        final Map<Long, Long> vmsOnHost = new LinkedHashMap<>();
        final Map<Long, Long> ramOnHost = new LinkedHashMap<>();
        final Map<Long, Long> bwOnHost = new LinkedHashMap<>();
        final Map<Long, Long> pesOnHost = new LinkedHashMap<>();
        for (NetworkVm vm : vms) {
            final VmConfig vmConfig = catalog.config(vm);
            final long hostId = hostByVm.getOrDefault((int) vm.getId(), -1L);
            placements.add(new VmPlacement(
                    definition.experimentId(),
                    scenario.configuration().id(),
                    (int) vm.getId(),
                    vmConfig.name(),
                    vmConfig.role(),
                    hostId,
                    vmConfig.pes(),
                    vmConfig.ramMb(),
                    vmConfig.totalMips(),
                    definition.allocationPolicy().label(),
                    definition.schedulingPolicy().label()));
            vmsOnHost.merge(hostId, 1L, Long::sum);
            ramOnHost.merge(hostId, vmConfig.ramMb(), Long::sum);
            bwOnHost.merge(hostId, vmConfig.bwMbps(), Long::sum);
            pesOnHost.merge(hostId, (long) vmConfig.pes(), Long::sum);
        }

        final Map<Long, Long> miByHost = new HashMap<>();
        final Map<String, Long> miByDepartment = new HashMap<>();
        long totalMi = 0;
        long inputMb = 0;
        long outputMb = 0;
        int completed = 0;
        int failed = 0;

        for (Cloudlet cloudlet : cloudlets) {
            final WorkloadSpec spec = specs.get(cloudlet.getId());
            final NetworkVm vm = cloudlet.getVm() instanceof NetworkVm networkVm ? networkVm : null;
            final long vmId = vm == null ? -1 : vm.getId();
            final long hostId = vm == null ? -1 : hostByVm.getOrDefault((int) vm.getId(), -1L);
            final boolean success = cloudlet.getStatus() == Cloudlet.Status.SUCCESS;
            final double start = success ? cloudlet.getExecStartTime() : 0;
            final double finish = success ? cloudlet.getFinishTime() : 0;
            final double execution = Math.max(0, finish - start);
            final double waiting = Math.max(0, cloudlet.getWaitingTime());
            final double cpuUtil = vm == null || execution <= 0
                    ? 0
                    : Math.min(100.0, (cloudlet.getTotalLength() / execution) / vm.getTotalMipsCapacity() * 100.0);
            final String status = success ? "SUCCESS" : cloudlet.getStatus().name();

            results.add(new CloudletResult(
                    definition.experimentId(),
                    scenario.configuration().id(),
                    cloudlet.getId(),
                    vmId,
                    hostId,
                    spec == null ? "" : spec.departmentId(),
                    spec == null ? "" : spec.taskType(),
                    start,
                    finish,
                    execution,
                    waiting,
                    costCalculator.directCloudletCost(cloudlet),
                    status,
                    definition.allocationPolicy().label(),
                    definition.schedulingPolicy().label(),
                    cpuUtil));

            if (success) {
                completed++;
                totalMi += cloudlet.getTotalLength();
                inputMb += cloudlet.getFileSize();
                outputMb += cloudlet.getOutputSize();
                miByHost.merge(hostId, cloudlet.getTotalLength(), Long::sum);
                if (spec != null) {
                    miByDepartment.merge(spec.departmentId(), cloudlet.getTotalLength(), Long::sum);
                }
            } else {
                failed++;
            }
        }

        final List<Double> waitingTimes = results.stream()
                .filter(r -> r.status().equals("SUCCESS"))
                .map(CloudletResult::waitingTime)
                .sorted()
                .toList();
        final double p95Waiting = waitingTimes.isEmpty()
                ? 0
                : waitingTimes.get(Math.max(0, (int) Math.ceil(waitingTimes.size() * 0.95) - 1));

        final double totalExecution = results.stream()
                .filter(r -> r.status().equals("SUCCESS"))
                .mapToDouble(CloudletResult::executionTime)
                .sum();
        final double totalWaiting = waitingTimes.stream().mapToDouble(Double::doubleValue).sum();

        hostUtilizations = new ArrayList<>();
        for (int hostIndex = 0; hostIndex < hostConfig.count(); hostIndex++) {
            final long hostId = hostIndex;
            final long hostMi = miByHost.getOrDefault(hostId, 0L);
            final double hostCapacity = hostConfig.totalMipsPerHost();
            final double cpu = makespan <= 0 ? 0 : Math.min(100.0, hostMi / hostCapacity / makespan * 100.0);
            hostUtilizations.add(new HostUtilization(
                    definition.experimentId(),
                    scenario.configuration().id(),
                    hostId,
                    vmsOnHost.getOrDefault(hostId, 0L).intValue(),
                    cpu,
                    ramOnHost.getOrDefault(hostId, 0L) * 100.0 / hostConfig.ramMb(),
                    bwOnHost.getOrDefault(hostId, 0L) * 100.0 / hostConfig.bwMbps(),
                    pesOnHost.getOrDefault(hostId, 0L) * 100.0 / hostConfig.pes(),
                    hostCapacity,
                    makespan <= 0 ? 0 : hostMi / makespan,
                    definition.allocationPolicy().label(),
                    definition.schedulingPolicy().label()));
        }

        final Map<Integer, VmCost> vmCosts = costCalculator.vmCosts(vms, cloudlets, catalog, makespan, hostByVm);
        final CostBreakdown costBreakdown = costCalculator.aggregate(vmCosts);
        final double totalCost = costBreakdown.total();
        final double cpuUtilization = makespan <= 0 ? 0 : Math.min(100.0,
                totalMi / hostConfig.totalClusterMips() / makespan * 100.0);

        final ExperimentMetrics metrics = new ExperimentMetrics(
                definition.experimentId(),
                scenario.configuration().id(),
                definition.allocationPolicy().label(),
                definition.schedulingPolicy().label(),
                cloudlets.size(),
                completed,
                failed,
                cloudlets.isEmpty() ? 0 : completed * 100.0 / cloudlets.size(),
                makespan,
                makespan <= 0 ? 0 : completed / makespan,
                makespan <= 0 ? 0 : completed * 3600.0 / makespan,
                totalExecution,
                completed == 0 ? 0 : totalExecution / completed,
                totalWaiting,
                completed == 0 ? 0 : totalWaiting / completed,
                p95Waiting,
                cpuUtilization,
                totalCost,
                completed == 0 ? 0 : totalCost / completed,
                inputMb,
                outputMb,
                brokerNetworkDelayMs);

        results.sort(Comparator.comparingLong(CloudletResult::cloudletId));
        placements.sort(Comparator.comparingInt(VmPlacement::vmId));
        return new ExperimentResult(
                definition,
                metrics,
                costBreakdown,
                vmCosts,
                List.copyOf(results),
                List.copyOf(placements),
                List.copyOf(hostUtilizations));
    }

    public Map<String, Long> departmentMi(final ExperimentResult result, final WorkloadScenario scenario) {
        final Map<Long, WorkloadSpec> specs = new HashMap<>();
        scenario.requests().forEach(spec -> specs.put(spec.id(), spec));
        final Map<String, Long> values = new LinkedHashMap<>();
        for (CloudletResult cloudlet : result.cloudlets()) {
            if (cloudlet.status().equals("SUCCESS")) {
                final WorkloadSpec spec = specs.get(cloudlet.cloudletId());
                if (spec != null) {
                    values.merge(spec.departmentId(), spec.lengthMi(), Long::sum);
                }
            }
        }
        return values;
    }
}
