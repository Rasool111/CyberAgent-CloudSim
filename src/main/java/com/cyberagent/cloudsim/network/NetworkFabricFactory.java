package com.cyberagent.cloudsim.network;

import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.network.NetworkDatacenter;
import org.cloudsimplus.hosts.network.NetworkHost;
import org.cloudsimplus.network.switches.AggregateSwitch;
import org.cloudsimplus.network.switches.EdgeSwitch;
import org.cloudsimplus.network.switches.RootSwitch;

import java.util.List;

/**
 * Builds the actual packet-level CloudSim Plus switch fabric. The switch
 * hierarchy mirrors the logical core/DMZ/LAN segmentation while remaining a
 * supported CloudSim Plus network model.
 */
public final class NetworkFabricFactory {
    private static final double LINK_BW_MBPS = 10_000;
    private static final double SWITCH_DELAY_MS = 0.5;

    private NetworkFabricFactory() {
    }

    public static NetworkFabric create(
            final CloudSimPlus simulation,
            final NetworkDatacenter datacenter,
            final List<NetworkHost> hosts) {
        final RootSwitch root = new RootSwitch(simulation, datacenter);
        root.setPorts(2);
        root.setDownlinkBandwidth(LINK_BW_MBPS);
        root.setSwitchingDelay(SWITCH_DELAY_MS);

        final AggregateSwitch dmz = new AggregateSwitch(simulation, datacenter);
        dmz.setPorts(1);
        dmz.setUplinkBandwidth(LINK_BW_MBPS);
        dmz.setDownlinkBandwidth(LINK_BW_MBPS);
        dmz.setSwitchingDelay(SWITCH_DELAY_MS);

        final AggregateSwitch lan = new AggregateSwitch(simulation, datacenter);
        lan.setPorts(1);
        lan.setUplinkBandwidth(LINK_BW_MBPS);
        lan.setDownlinkBandwidth(LINK_BW_MBPS);
        lan.setSwitchingDelay(SWITCH_DELAY_MS);

        final EdgeSwitch dmzEdge = new EdgeSwitch(simulation, datacenter);
        dmzEdge.setPorts(4);
        dmzEdge.setUplinkBandwidth(LINK_BW_MBPS);
        dmzEdge.setDownlinkBandwidth(LINK_BW_MBPS);
        dmzEdge.setSwitchingDelay(SWITCH_DELAY_MS);

        final EdgeSwitch lanEdge = new EdgeSwitch(simulation, datacenter);
        lanEdge.setPorts(4);
        lanEdge.setUplinkBandwidth(LINK_BW_MBPS);
        lanEdge.setDownlinkBandwidth(LINK_BW_MBPS);
        lanEdge.setSwitchingDelay(SWITCH_DELAY_MS);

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
}
