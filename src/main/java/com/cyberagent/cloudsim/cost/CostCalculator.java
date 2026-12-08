package com.cyberagent.cloudsim.cost;

import com.cyberagent.cloudsim.config.CostRates;
import com.cyberagent.cloudsim.config.VmConfig;
import com.cyberagent.cloudsim.datacenter.VmCatalog;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.vms.network.NetworkVm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Explicit cost model. Cloudlet.getCost() is not used, so CPU is never counted
 * twice. All units are stated in the method names and in the report.
 *
 * Total experiment cost = sum of VM infrastructure costs:
 *  - CPU: total cloudlet MI (Cloudlet.getTotalLength() = length x PEs) x CPU rate per MI
 *  - memory: VM RAM (MB) x VM lifetime (s) x rate per MB-second
 *  - storage: VM disk (GB) x VM lifetime (h) x rate per GB-hour
 *  - bandwidth: request input + output (MB) x rate per MB
 *  - platform: VM lifetime (s) x platform rate per second
 *
 * The per-cloudlet CSV cost includes direct CPU and bandwidth only. Memory,
 * storage and platform charges are provisioned per VM and reported separately.
 */
public final class CostCalculator {
    private final CostRates rates;

    public CostCalculator(final CostRates rates) {
        this.rates = rates;
    }

    public double directCloudletCost(final Cloudlet cloudlet) {
        final double cpu = cloudlet.getTotalLength() * rates.cpuPerMi();
        final double transferMb = cloudlet.getFileSize() + cloudlet.getOutputSize();
        return cpu + transferMb * rates.bandwidthPerMb();
    }

    public Map<Integer, VmCost> vmCosts(
            final List<NetworkVm> vms,
            final List<Cloudlet> cloudlets,
            final VmCatalog catalog,
            final double experimentDurationSeconds,
            final Map<Integer, Long> hostByVm) {
        final Map<Integer, List<Cloudlet>> byVm = new LinkedHashMap<>();
        for (Cloudlet cloudlet : cloudlets) {
            if (cloudlet.getVm() instanceof NetworkVm vm) {
                byVm.computeIfAbsent((int) vm.getId(), ignored -> new ArrayList<>()).add(cloudlet);
            }
        }

        final Map<Integer, VmCost> result = new LinkedHashMap<>();
        for (NetworkVm vm : vms) {
            final VmConfig config = catalog.config(vm);
            final List<Cloudlet> assigned = byVm.getOrDefault((int) vm.getId(), List.of());
            final double cpu = assigned.stream()
                    .mapToLong(Cloudlet::getTotalLength)
                    .sum() * rates.cpuPerMi();
            final double transferMb = assigned.stream()
                    .mapToLong(c -> c.getFileSize() + c.getOutputSize())
                    .sum();
            final double memory = config.ramMb() * experimentDurationSeconds * rates.memoryPerMbSecond();
            final double storage = (config.storageMb() / 1024.0)
                    * (experimentDurationSeconds / 3600.0)
                    * rates.storagePerGbHour();
            final double bandwidth = transferMb * rates.bandwidthPerMb();
            final double platform = experimentDurationSeconds * rates.vmPlatformPerSecond();
            final long hostId = hostByVm.getOrDefault((int) vm.getId(), -1L);
            result.put((int) vm.getId(), new VmCost(
                    (int) vm.getId(),
                    config.name(),
                    config.role(),
                    hostId,
                    assigned.size(),
                    cpu,
                    memory,
                    storage,
                    bandwidth,
                    platform,
                    cpu + memory + storage + bandwidth + platform));
        }
        return result;
    }

    public CostBreakdown aggregate(final Map<Integer, VmCost> vmCosts) {
        double cpu = 0;
        double memory = 0;
        double storage = 0;
        double bandwidth = 0;
        double platform = 0;
        for (VmCost cost : vmCosts.values()) {
            cpu += cost.cpuCost();
            memory += cost.memoryCost();
            storage += cost.storageCost();
            bandwidth += cost.bandwidthCost();
            platform += cost.platformCost();
        }
        return new CostBreakdown(cpu, memory, storage, bandwidth, platform);
    }
}
