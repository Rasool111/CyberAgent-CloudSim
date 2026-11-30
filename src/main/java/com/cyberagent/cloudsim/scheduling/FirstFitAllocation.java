package com.cyberagent.cloudsim.scheduling;

import org.cloudsimplus.allocationpolicies.VmAllocationPolicyAbstract;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.vms.Vm;

import java.util.Optional;

/**
 * First Fit: scan hosts in stable list order and select the first host with
 * enough free PEs, RAM, bandwidth and storage.
 */
public final class FirstFitAllocation extends VmAllocationPolicyAbstract {
    @Override
    protected Optional<Host> defaultFindHostForVm(final Vm vm) {
        return getHostList().stream()
                .filter(host -> host.isSuitableForVm(vm))
                .findFirst();
    }
}
