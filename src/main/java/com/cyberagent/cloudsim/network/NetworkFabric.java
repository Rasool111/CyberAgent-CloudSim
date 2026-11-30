package com.cyberagent.cloudsim.network;

import org.cloudsimplus.network.switches.AggregateSwitch;
import org.cloudsimplus.network.switches.EdgeSwitch;
import org.cloudsimplus.network.switches.RootSwitch;

public record NetworkFabric(
        RootSwitch rootSwitch,
        AggregateSwitch dmzAggregateSwitch,
        AggregateSwitch lanAggregateSwitch,
        EdgeSwitch dmzEdgeSwitch,
        EdgeSwitch lanEdgeSwitch) {
}
