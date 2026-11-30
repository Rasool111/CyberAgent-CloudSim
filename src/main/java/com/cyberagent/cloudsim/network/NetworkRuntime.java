package com.cyberagent.cloudsim.network;

import org.cloudsimplus.core.SimEntity;
import org.cloudsimplus.network.switches.AggregateSwitch;
import org.cloudsimplus.network.switches.EdgeSwitch;
import org.cloudsimplus.network.switches.RootSwitch;
import org.cloudsimplus.network.topologies.BriteNetworkTopology;

import java.util.Map;

public record NetworkRuntime(
        BriteNetworkTopology topology,
        Map<String, SimEntity> logicalEntities,
        RootSwitch rootSwitch,
        AggregateSwitch dmzAggregateSwitch,
        AggregateSwitch lanAggregateSwitch,
        EdgeSwitch dmzEdgeSwitch,
        EdgeSwitch lanEdgeSwitch,
        double brokerToDatacenterDelayMs) {
}
