package com.cyberagent.cloudsim.network;

import com.cyberagent.cloudsim.config.NetworkLinkSpec;
import com.cyberagent.cloudsim.config.NetworkNodeSpec;
import org.cloudsimplus.brokers.DatacenterBroker;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.core.SimEntity;
import org.cloudsimplus.datacenters.network.NetworkDatacenter;
import org.cloudsimplus.network.topologies.BriteNetworkTopology;
import org.cloudsimplus.vms.network.NetworkVm;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Maps the 14 logical company nodes onto real CloudSim entities (switches,
 * network VMs or SimEntity network devices) and registers every configured
 * link in CloudSim Plus' BRITE topology engine.
 */
public final class NetworkTopologyBuilder {
    private NetworkTopologyBuilder() {
    }

    public static NetworkRuntime build(
            final CloudSimPlus simulation,
            final NetworkDatacenter datacenter,
            final DatacenterBroker broker,
            final NetworkFabric fabric,
            final List<NetworkVm> vms,
            final NetworkTopologyModel model) {
        final BriteNetworkTopology topology = new BriteNetworkTopology();
        final Map<String, SimEntity> entities = new LinkedHashMap<>();

        for (NetworkNodeSpec node : model.nodes()) {
            entities.put(node.nodeId(), mapNode(node, fabric, vms));
        }
        final NetworkNode internet = new NetworkNode(model.externalNode());

        for (NetworkLinkSpec link : model.links()) {
            final SimEntity source = entityFor(link.source(), model, entities, internet);
            final SimEntity target = entityFor(link.target(), model, entities, internet);
            topology.addLink(source, target, link.bandwidthMbps(), link.delayMs());
        }

        // Synthetic control-plane endpoints let CloudSim route broker and
        // datacenter events through the company ingress path. They are outside
        // the 14-node company inventory and are documented separately.
        topology.addLink(broker, internet, 1_000, 1.0);
        topology.addLink(datacenter, entities.get("SW-Core"), 10_000, 0.5);
        simulation.setNetworkTopology(topology);

        final double brokerDelay = topology.getDelay(broker, datacenter);
        if (!(brokerDelay > 0)) {
            throw new IllegalStateException("Network topology did not produce a positive broker-to-datacenter delay");
        }

        return new NetworkRuntime(
                topology,
                Map.copyOf(entities),
                fabric.rootSwitch(),
                fabric.dmzAggregateSwitch(),
                fabric.lanAggregateSwitch(),
                fabric.dmzEdgeSwitch(),
                fabric.lanEdgeSwitch(),
                brokerDelay);
    }

    private static SimEntity entityFor(
            final String id,
            final NetworkTopologyModel model,
            final Map<String, SimEntity> entities,
            final NetworkNode internet) {
        if (id.equalsIgnoreCase(model.externalNode())) {
            return internet;
        }
        final SimEntity entity = entities.get(id);
        if (entity == null) {
            throw new IllegalArgumentException("No simulation mapping for logical node " + id);
        }
        return entity;
    }

    private static SimEntity mapNode(
            final NetworkNodeSpec node,
            final NetworkFabric fabric,
            final List<NetworkVm> vms) {
        final String mapping = node.simulationMapping();
        if (mapping.equalsIgnoreCase("SimEntityNullBase")) {
            return new NetworkNode(node.nodeId() + " " + node.name());
        }
        return switch (mapping) {
            case "RootSwitch" -> fabric.rootSwitch();
            case "AggregateSwitch" -> node.securityZone().equalsIgnoreCase("DMZ")
                    ? fabric.dmzAggregateSwitch()
                    : fabric.lanAggregateSwitch();
            default -> {
                // CloudSim VMs are not SimEntity instances in CloudSim Plus 8.
                // Service nodes therefore use real SimEntity topology endpoints;
                // the VM-to-node mapping is documented and validated separately.
                if (!mapping.startsWith("NetworkVm")) {
                    throw new IllegalArgumentException("Unsupported simulation mapping: " + mapping);
                }
                yield new NetworkNode(node.nodeId() + " " + node.name());
            }
        };
    }
}
