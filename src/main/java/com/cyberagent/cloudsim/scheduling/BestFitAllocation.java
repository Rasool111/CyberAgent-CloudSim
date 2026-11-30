package com.cyberagent.cloudsim.scheduling;

import org.cloudsimplus.allocationpolicies.VmAllocationPolicyAbstract;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.vms.Vm;

import java.util.Comparator;
import java.util.Optional;

/**
 * Best Fit: among suitable hosts, choose the host with the least remaining
 * capacity after the VM could be placed. Free PEs are the primary measure,
 * with free RAM and host ID used as deterministic tie-breakers.
 */
public final class BestFitAllocation extends VmAllocationPolicyAbstract {
    private static final Comparator<Host> TIGHTEST = Comparator
            .comparingLong(Host::getFreePesNumber)
            .thenComparingLong(host -> host.getRam().getAvailableResource())
            .thenComparingLong(Host::getId);

    @Override
    protected Optional<Host> defaultFindHostForVm(final Vm vm) {
        return getHostList().stream()
                .filter(host -> host.isSuitableForVm(vm))
                .min(TIGHTEST);
    }
}
