package com.cyberagent.cloudsim.network;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import com.cyberagent.cloudsim.config.HostConfig;
import com.cyberagent.cloudsim.config.NetworkLinkSpec;
import com.cyberagent.cloudsim.datacenter.HostFactory;
import org.cloudsimplus.brokers.DatacenterBrokerSimple;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.cloudlets.network.CloudletExecutionTask;
import org.cloudsimplus.cloudlets.network.CloudletReceiveTask;
import org.cloudsimplus.cloudlets.network.CloudletSendTask;
import org.cloudsimplus.cloudlets.network.NetworkCloudlet;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.network.NetworkDatacenter;
import org.cloudsimplus.hosts.network.NetworkHost;
import org.cloudsimplus.network.VmPacket;
import org.cloudsimplus.schedulers.cloudlet.CloudletSchedulerTimeShared;
import org.cloudsimplus.vms.network.NetworkVm;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkDataPlaneTest {
    private static final Set<String> SERVER_NODES = Set.of(
            "WEB1", "WEB2", "API1", "API2", "DB1", "DB2", "ST1", "MON1");

    @Test
    void networkCloudletsExchangePacketsThroughTheSwitchFabric() {
        final NetworkTopologyModel model = new NetworkTopologyModel(ConfigLoader.loadDefault());
        final PacketRun run = runPackets(model);

        assertEquals(Cloudlet.Status.SUCCESS, run.firstStatus());
        assertEquals(Cloudlet.Status.SUCCESS, run.secondStatus());
        assertTrue(run.requestTransferSeconds() > 0, "request must experience network delay");
        assertTrue(run.responseTransferSeconds() > 0, "response must experience network delay");
    }

    @Test
    void configuredAccessBandwidthChangesPacketTransferTime() {
        final double slow = runPackets(modelWithAccessLinks(100, 1)).requestTransferSeconds();
        final double fast = runPackets(modelWithAccessLinks(10_000, 1)).requestTransferSeconds();

        assertTrue(slow > fast,
                "a 100 Mbps configured access link must be slower than a 10 Gbps link (slow=%s fast=%s)"
                        .formatted(slow, fast));
    }

    @Test
    void configuredLinkDelayChangesFabricAndBrokerDelay() {
        final NetworkTopologyModel low = modelWithIngressDelay(20);
        final NetworkTopologyModel high = modelWithIngressDelay(40);

        final Runtime lowRuntime = buildRuntime(low);
        final Runtime highRuntime = buildRuntime(high);

        assertEquals(0.001, lowRuntime.fabric().dmzEdgeSwitch().getSwitchingDelay(), 1e-12);
        assertEquals(0.05, buildRuntime(modelWithAccessLinks(10_000, 50))
                .fabric().dmzEdgeSwitch().getSwitchingDelay(), 1e-12);
        assertTrue(highRuntime.brokerDelayMs() > lowRuntime.brokerDelayMs(),
                "configured ingress delay must increase broker-to-datacenter delay");
        assertTrue(highRuntime.brokerDelayMs() - lowRuntime.brokerDelayMs() >= 19.9,
                "10 ms ingress delay change must appear in the measured delay");
    }

    @Test
    void allLogicalNetworkNodesAreRealSimEntities() {
        final Runtime runtime = buildRuntime(new NetworkTopologyModel(ConfigLoader.loadDefault()));
        assertTrue(runtime.network().logicalEntities().values().stream()
                .allMatch(entity -> entity.getId() >= 0));
        assertTrue(runtime.network().logicalEntities().values().stream()
                .filter(NetworkNode.class::isInstance)
                .map(NetworkNode.class::cast)
                .allMatch(node -> node.getSimulation() != null && !node.getName().isBlank()));
    }

    private static NetworkTopologyModel modelWithAccessLinks(final double bandwidthMbps, final double delayMs) {
        final AppConfig config = ConfigLoader.loadDefault();
        final List<NetworkLinkSpec> links = config.networkLinks().stream()
                .map(link -> SERVER_NODES.contains(link.target())
                        ? new NetworkLinkSpec(link.source(), link.target(), bandwidthMbps, delayMs,
                                link.securityBoundary())
                        : link)
                .toList();
        return new NetworkTopologyModel(config.networkNodes(), links, config.externalNetworkNode());
    }

    private static NetworkTopologyModel modelWithIngressDelay(final double delayMs) {
        final AppConfig config = ConfigLoader.loadDefault();
        final List<NetworkLinkSpec> links = config.networkLinks().stream()
                .map(link -> link.source().equals("Internet") && link.target().equals("R1")
                        ? new NetworkLinkSpec(link.source(), link.target(), link.bandwidthMbps(), delayMs,
                                link.securityBoundary())
                        : link)
                .toList();
        return new NetworkTopologyModel(config.networkNodes(), links, config.externalNetworkNode());
    }

    private static Runtime buildRuntime(final NetworkTopologyModel model) {
        final CloudSimPlus simulation = new CloudSimPlus();
        final List<NetworkHost> hosts = HostFactory.create(new HostConfig(4, 4, 10_000, 8192, 102_400, 10_000));
        final NetworkDatacenter datacenter = new NetworkDatacenter(simulation, hosts);
        final DatacenterBrokerSimple broker = new DatacenterBrokerSimple(simulation, "TopologyTestBroker");
        final NetworkFabric fabric = NetworkFabricFactory.create(simulation, datacenter, hosts, model);
        final NetworkRuntime network = NetworkTopologyBuilder.build(
                simulation, datacenter, broker, fabric, List.of(), model);
        return new Runtime(fabric, network);
    }

    private static PacketRun runPackets(final NetworkTopologyModel model) {
        final CloudSimPlus simulation = new CloudSimPlus();
        final List<NetworkHost> hosts = HostFactory.create(new HostConfig(2, 4, 10_000, 8192, 102_400, 10_000));
        final List<NetworkVm> vms = new ArrayList<>();
        for (int id = 1; id <= 2; id++) {
            final NetworkVm vm = new NetworkVm(id, 10_000, 1);
            vm.setRam(8192).setBw(1000).setSize(102_400)
                    .setCloudletScheduler(new CloudletSchedulerTimeShared());
            vms.add(vm);
        }
        final NetworkDatacenter datacenter = new NetworkDatacenter(simulation, hosts);
        datacenter.setSchedulingInterval(1.0);
        final DatacenterBrokerSimple broker = new DatacenterBrokerSimple(simulation, "NetworkTestBroker");
        broker.setShutdownWhenIdle(true);
        NetworkFabricFactory.create(simulation, datacenter, hosts, model);

        final NetworkCloudlet first = new NetworkCloudlet(1, 1000, 1);
        final NetworkCloudlet second = new NetworkCloudlet(2, 1000, 1);
        first.setFileSize(1).setOutputSize(1);
        second.setFileSize(1).setOutputSize(1);
        first.setVm(vms.get(0));
        second.setVm(vms.get(1));

        final CloudletSendTask firstSend = new CloudletSendTask(0);
        firstSend.setMemory(1);
        first.addTask(firstSend);
        final CloudletReceiveTask firstReceive = new CloudletReceiveTask(1, vms.get(1));
        firstReceive.setExpectedPacketsToReceive(1).setMemory(1);
        first.addTask(firstReceive);
        final CloudletExecutionTask firstExecution = new CloudletExecutionTask(2, 1000);
        firstExecution.setMemory(1);
        first.addTask(firstExecution);

        final CloudletReceiveTask secondReceive = new CloudletReceiveTask(0, vms.get(0));
        secondReceive.setExpectedPacketsToReceive(1).setMemory(1);
        second.addTask(secondReceive);
        final CloudletExecutionTask secondExecution = new CloudletExecutionTask(1, 1000);
        secondExecution.setMemory(1);
        second.addTask(secondExecution);
        final CloudletSendTask secondSend = new CloudletSendTask(2);
        secondSend.setMemory(1);
        second.addTask(secondSend);

        final VmPacket request = firstSend.addPacket(second, 1_000_000);
        final VmPacket response = secondSend.addPacket(first, 1_000_000);

        broker.submitVmList(vms);
        broker.bindCloudletToVm(first, vms.get(0));
        broker.bindCloudletToVm(second, vms.get(1));
        broker.submitCloudletList(List.of(first, second));
        simulation.start();

        return new PacketRun(
                first.getStatus(), second.getStatus(),
                request.getReceiveTime() - request.getSendTime(),
                response.getReceiveTime() - response.getSendTime());
    }

    private record Runtime(NetworkFabric fabric, NetworkRuntime network) {
        double brokerDelayMs() {
            return network.brokerToDatacenterDelayMs();
        }
    }

    private record PacketRun(
            Cloudlet.Status firstStatus,
            Cloudlet.Status secondStatus,
            double requestTransferSeconds,
            double responseTransferSeconds) {
    }
}
