package com.cyberagent.cloudsim.network;

import com.cyberagent.cloudsim.config.NetworkLinkSpec;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.network.NetworkDatacenter;
import org.cloudsimplus.hosts.network.NetworkHost;
import org.cloudsimplus.network.switches.AggregateSwitch;
import org.cloudsimplus.network.switches.EdgeSwitch;
import org.cloudsimplus.network.switches.RootSwitch;

import java.util.List;

/**
 * Builds the packet-level CloudSim Plus switch fabric from the university
 * network configuration. Every bandwidth is in Mbps and every configured
 * delay is converted from milliseconds to CloudSim seconds before being
 * passed to the switch API. No hard-coded fabric bandwidth or latency remains.
 */
public final class NetworkFabricFactory {
    private NetworkFabricFactory() {
    }

    public static NetworkFabric create(
            final CloudSimPlus simulation,
            final NetworkDatacenter datacenter,
            final List<NetworkHost> hosts,
            final NetworkTopologyModel model) {
        final NetworkLinkSpec core = link(model, "FW1", "SW-Core");
        final NetworkLinkSpec dmzCore = link(model, "SW-Core", "SW-DMZ");
        final NetworkLinkSpec lanCore = link(model, "SW-Core", "SW-LAN");
        final NetworkLinkSpec dmzAccess = link(model, "LB1", "WEB1");
        final NetworkLinkSpec lanAccess = link(model, "SW-LAN", "API1");

        final RootSwitch root = new RootSwitch(simulation, datacenter);
        root.setPorts(2);
        root.setDownlinkBandwidth(core.bandwidthMbps());
        root.setSwitchingDelay(toSeconds(core.delayMs()));

        final AggregateSwitch dmz = new AggregateSwitch(simulation, datacenter);
        dmz.setPorts(1);
        dmz.setUplinkBandwidth(dmzCore.bandwidthMbps());
        dmz.setDownlinkBandwidth(dmzAccess.bandwidthMbps());
        dmz.setSwitchingDelay(toSeconds(dmzCore.delayMs()));

        final AggregateSwitch lan = new AggregateSwitch(simulation, datacenter);
        lan.setPorts(1);
        lan.setUplinkBandwidth(lanCore.bandwidthMbps());
        lan.setDownlinkBandwidth(lanAccess.bandwidthMbps());
        lan.setSwitchingDelay(toSeconds(lanCore.delayMs()));

        final EdgeSwitch dmzEdge = new EdgeSwitch(simulation, datacenter);
        dmzEdge.setPorts(4);
        dmzEdge.setUplinkBandwidth(dmzCore.bandwidthMbps());
        dmzEdge.setDownlinkBandwidth(dmzAccess.bandwidthMbps());
        dmzEdge.setSwitchingDelay(toSeconds(dmzAccess.delayMs()));

        final EdgeSwitch lanEdge = new EdgeSwitch(simulation, datacenter);
        lanEdge.setPorts(4);
        lanEdge.setUplinkBandwidth(lanCore.bandwidthMbps());
        lanEdge.setDownlinkBandwidth(lanAccess.bandwidthMbps());
        lanEdge.setSwitchingDelay(toSeconds(lanAccess.delayMs()));

        root.getDownlinkSwitches().add(dmz);
        root.getDownlinkSwitches().add(lan);
        dmz.getUplinkSwitches().add(root);
        dmz.getDownlinkSwitches().add(dmzEdge);
        dmzEdge.getUplinkSwitches().add(dmz);
        lan.getUplinkSwitches().add(root);
        lan.getDownlinkSwitches().add(lanEdge);
        lanEdge.getUplinkSwitches().add(lan);

        datacenter.addSwitch(root);
        datacenter.addSwitch(dmz);
        datacenter.addSwitch(lan);
        datacenter.addSwitch(dmzEdge);
        datacenter.addSwitch(lanEdge);

        // The physical pool is shared. The first two hosts are attached to the
        // DMZ edge and the remaining two to the internal LAN edge.
        for (int i = 0; i < hosts.size(); i++) {
            if (i < 2) {
                dmzEdge.connectHost(hosts.get(i));
            } else {
                lanEdge.connectHost(hosts.get(i));
            }
        }

        return new NetworkFabric(root, dmz, lan, dmzEdge, lanEdge);
    }

    private static NetworkLinkSpec link(final NetworkTopologyModel model, final String a, final String b) {
        return model.linkBetween(a, b)
                .orElseThrow(() -> new IllegalStateException("Missing configured link " + a + " -> " + b));
    }

    private static double toSeconds(final double delayMs) {
        return delayMs / 1000.0;
    }
}
