package com.cyberagent.cloudsim.scheduling;

import org.cloudsimplus.allocationpolicies.VmAllocationPolicyAbstract;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.vms.Vm;

import java.util.Comparator;
import java.util.Optional;

/**
 * Worst Fit: among suitable hosts, choose the host with the most free PEs
 * (then most free RAM), deliberately spreading VMs across the physical pool.
 */
public final class WorstFitAllocation extends VmAllocationPolicyAbstract {
    @Override
    protected Optional<Host> defaultFindHostForVm(final Vm vm) {
        return getHostList().stream()
                .filter(host -> host.isSuitableForVm(vm))
                .sorted(Comparator
                        .comparingLong(Host::getFreePesNumber)
                        .thenComparingLong(host -> host.getRam().getAvailableResource())
                        .reversed()
                        .thenComparingLong(Host::getId))
                .findFirst();
    }
}
