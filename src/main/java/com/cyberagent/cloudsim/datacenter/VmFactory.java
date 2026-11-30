package com.cyberagent.cloudsim.datacenter;

import com.cyberagent.cloudsim.config.VmConfig;
import com.cyberagent.cloudsim.scheduling.CloudletSchedulerFactory;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;
import org.cloudsimplus.vms.network.NetworkVm;

import java.util.ArrayList;
import java.util.List;

public final class VmFactory {
    private VmFactory() {
    }

    public static List<NetworkVm> create(final List<VmConfig> configs, final SchedulingPolicyType schedulingPolicy) {
        final List<NetworkVm> vms = new ArrayList<>();
        for (VmConfig config : configs) {
            final NetworkVm vm = new NetworkVm(config.vmId(), config.mipsPerPe(), config.pes());
            vm.setRam(config.ramMb())
                    .setBw(config.bwMbps())
                    .setSize(config.storageMb())
                    .setCloudletScheduler(CloudletSchedulerFactory.create(schedulingPolicy));
            vm.setDescription(config.name() + " [" + config.role() + "]");
            vm.enableUtilizationStats();
            vms.add(vm);
        }
        return vms;
    }
}
