package com.cyberagent.cloudsim.datacenter;

import com.cyberagent.cloudsim.config.HostConfig;
import org.cloudsimplus.hosts.network.NetworkHost;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class HostFactoryTest {

    @Test
    void doesNotEnableUnusedHostStateHistory() {
        final List<NetworkHost> hosts = HostFactory.create(
                new HostConfig(2, 4, 10_000, 8192, 102_400, 10_000));

        assertTrue(hosts.stream().noneMatch(NetworkHost::isStateHistoryEnabled),
                "Host state history is unused and grows on every update; it must stay disabled");
    }
}
