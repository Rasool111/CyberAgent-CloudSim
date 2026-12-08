package com.cyberagent.cloudsim.network;

import com.cyberagent.cloudsim.config.NetworkLinkSpec;
import com.cyberagent.cloudsim.config.NetworkNodeSpec;
import org.cloudsimplus.brokers.DatacenterBroker;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.core.SimEntity;
import org.cloudsimplus.datacenters.network.NetworkDatacenter;
import org.cloudsimplus.network.topologies.BriteNetworkTopology;
import org.cloudsimplus.vms.network.NetworkVm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Maps the 14 logical company nodes onto real CloudSim Plus entities and
 * registers every configured link in the BRITE control-plane topology.
 * Millisecond values from the CSV are converted to CloudSim seconds before
 * being passed to the topology engine.
 */
public final class NetworkTopologyBuilder {
    private static final Pattern VM_ID_PATTERN = Pattern.compile("NetworkVm\\s*(\\d+)");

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
            entities.put(node.nodeId(), mapNode(simulation, node, fabric));
        }
        final NetworkNode internet = new NetworkNode(simulation, model.externalNode(), model.externalNode());

        for (NetworkLinkSpec link : model.links()) {
            final SimEntity source = entityFor(link.source(), model, entities, internet);
            final SimEntity target = entityFor(link.target(), model, entities, internet);
            topology.addLink(source, target, link.bandwidthMbps(), toSeconds(link.delayMs()));
        }

        // Control-plane attachments for the broker and the datacenter. They are
        // outside the 14-node company inventory; their bandwidth and delay are
        // derived from configured links rather than hard-coded literals.
        final NetworkLinkSpec ingress = requiredLink(model, model.externalNode(), "R1");
        final NetworkLinkSpec datacenterUplink = requiredLink(model, "FW1", "SW-Core");
        topology.addLink(broker, internet, ingress.bandwidthMbps(), toSeconds(ingress.delayMs()));
        topology.addLink(datacenter, entities.get("SW-Core"),
                datacenterUplink.bandwidthMbps(), toSeconds(datacenterUplink.delayMs()));
        simulation.setNetworkTopology(topology);

        final double brokerDelaySeconds = topology.getDelay(broker, datacenter);
        if (!(brokerDelaySeconds > 0)) {
            throw new IllegalStateException("Network topology did not produce a positive broker-to-datacenter delay");
        }
        final double brokerDelayMs = brokerDelaySeconds * 1000.0;

        return new NetworkRuntime(
                topology,
                Map.copyOf(entities),
                fabric.rootSwitch(),
                fabric.dmzAggregateSwitch(),
                fabric.lanAggregateSwitch(),
                fabric.dmzEdgeSwitch(),
                fabric.lanEdgeSwitch(),
                brokerDelayMs);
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
            final CloudSimPlus simulation,
            final NetworkNodeSpec node,
            final NetworkFabric fabric) {
        final String mapping = node.simulationMapping();
        if (mapping.equalsIgnoreCase("RootSwitch")) {
            return fabric.rootSwitch();
        }
        if (mapping.equalsIgnoreCase("AggregateSwitch")) {
            return node.securityZone().equalsIgnoreCase("DMZ")
                    ? fabric.dmzAggregateSwitch()
                    : fabric.lanAggregateSwitch();
        }
        if (mapping.startsWith("NetworkVm") || mapping.equalsIgnoreCase("SimEntityNullBase")) {
            return new NetworkNode(simulation, node.nodeId(), node.nodeId() + " " + node.name(), vmIds(mapping));
        }
        throw new IllegalArgumentException("Unsupported simulation mapping: " + mapping);
    }

    private static List<Integer> vmIds(final String mapping) {
        final List<Integer> ids = new ArrayList<>();
        final Matcher matcher = VM_ID_PATTERN.matcher(mapping);
        while (matcher.find()) {
            ids.add(Integer.parseInt(matcher.group(1)));
        }
        return ids;
    }

    private static NetworkLinkSpec requiredLink(
            final NetworkTopologyModel model, final String source, final String target) {
        return model.linkBetween(source, target)
                .orElseThrow(() -> new IllegalStateException("Missing configured link " + source + " -> " + target));
    }

    private static double toSeconds(final double delayMs) {
        return delayMs / 1000.0;
    }
}
