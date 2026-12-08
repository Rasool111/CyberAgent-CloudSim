package com.cyberagent.cloudsim.network;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import com.cyberagent.cloudsim.datacenter.HostFactory;
import com.cyberagent.cloudsim.datacenter.VmCatalog;
import com.cyberagent.cloudsim.datacenter.VmFactory;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;
import com.cyberagent.cloudsim.workloads.CloudletGenerator;
import com.cyberagent.cloudsim.workloads.WorkloadScenario;
import org.cloudsimplus.brokers.DatacenterBrokerSimple;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.network.NetworkDatacenter;
import org.cloudsimplus.hosts.network.NetworkHost;
import org.cloudsimplus.vms.network.NetworkVm;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SpaceShared executes one cloudlet per PE and does not release a PE while a
 * NetworkCloudlet is blocked waiting for a peer packet. A workload that makes
 * every client wait for a response before its server can start can therefore
 * fill every PE with waiting clients. This test runs a realistic multi-cloudlet
 * workload under SpaceShared and stops at a bounded simulated time.
 */
class NetworkSpaceSharedTest {
    @Test
    void spaceSharedWorkloadCompletesWithoutWaitingForever() {
        final AppConfig config = ConfigLoader.loadDefault();
        final CloudSimPlus simulation = new CloudSimPlus();
        final List<NetworkHost> hosts = HostFactory.create(config.host());
        final List<NetworkVm> vms = VmFactory.create(config.vms(), SchedulingPolicyType.SPACE_SHARED);
        final NetworkDatacenter datacenter = new NetworkDatacenter(simulation, hosts);
        datacenter.setSchedulingInterval(0.5);
        final DatacenterBrokerSimple broker = new DatacenterBrokerSimple(simulation, "SpaceSharedNetworkTest");
        broker.setShutdownWhenIdle(true);
        final NetworkTopologyModel model = new NetworkTopologyModel(config);
        final NetworkFabric fabric = NetworkFabricFactory.create(simulation, datacenter, hosts, model);
        NetworkTopologyBuilder.build(simulation, datacenter, broker, fabric, vms, model);

        final WorkloadScenario scenario = new CloudletGenerator(config)
                .generate(config.scenario("normal"));
        final VmCatalog catalog = new VmCatalog(vms, config.vms());
        final List<Cloudlet> cloudlets = NetworkWorkloadBuilder.build(scenario, catalog);

        broker.submitVmList(vms);
        cloudlets.forEach(cloudlet -> broker.bindCloudletToVm(cloudlet, cloudlet.getVm()));
        broker.submitCloudletList(cloudlets);
        simulation.terminateAt(1200);
        simulation.start();

        final long success = cloudlets.stream().filter(c -> c.getStatus() == Cloudlet.Status.SUCCESS).count();
        assertTrue(success > 0, "the bounded run must make progress");
        assertEquals(cloudlets.size(), success,
                "all SpaceShared network cloudlets must complete within the bounded run");
    }
}
