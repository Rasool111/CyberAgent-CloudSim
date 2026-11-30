package com.cyberagent.cloudsim.datacenter;

import com.cyberagent.cloudsim.config.HostConfig;
import org.cloudsimplus.hosts.network.NetworkHost;
import org.cloudsimplus.resources.Pe;
import org.cloudsimplus.resources.PeSimple;
import org.cloudsimplus.schedulers.vm.VmSchedulerTimeShared;

import java.util.ArrayList;
import java.util.List;

public final class HostFactory {
    private HostFactory() {
    }

    public static List<NetworkHost> create(final HostConfig config) {
        final List<NetworkHost> hosts = new ArrayList<>();
        for (int i = 0; i < config.count(); i++) {
            final List<Pe> pes = new ArrayList<>();
            for (int p = 0; p < config.pes(); p++) {
                pes.add(new PeSimple(config.mipsPerPe()));
            }
            final NetworkHost host = new NetworkHost(config.ramMb(), config.bwMbps(), config.storageMb(), pes);
            host.setVmScheduler(new VmSchedulerTimeShared());
            host.setStateHistoryEnabled(true);
            host.enableUtilizationStats();
            hosts.add(host);
        }
        return hosts;
    }
}
