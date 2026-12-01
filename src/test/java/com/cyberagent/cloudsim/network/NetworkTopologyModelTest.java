package com.cyberagent.cloudsim.network;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkTopologyModelTest {
    private final AppConfig config = ConfigLoader.loadDefault();
    private final NetworkTopologyModel topology = new NetworkTopologyModel(config);

    @Test
    void validatesFourteenNodesAndFourteenLinks() {
        assertEquals(14, topology.nodes().size());
        assertEquals(14, topology.nodes().stream().map(n -> n.nodeId()).distinct().count());
        assertEquals(14, topology.links().size());
        assertTrue(topology.isConnected("R1"));
        assertEquals("Internet", topology.externalNode());
    }

    @Test
    void computesConfiguredShortestPathDelays() {
        assertEquals(20.0, topology.shortestPathDelayMs("Internet", "R1"), 0.0001);
        assertEquals(5.0, topology.shortestPathDelayMs("R1", "WEB1"), 0.0001);
        assertEquals(4.0, topology.shortestPathDelayMs("R1", "DB1"), 0.0001);
        assertEquals(3.0, topology.shortestPathDelayMs("WEB1", "API1"), 0.0001);
    }

    @Test
    void findsBottleneckBandwidth() {
        assertEquals(100.0, topology.bottleneckBandwidthMbps("Internet", "WEB1"), 0.0001);
        assertEquals(10_000.0, topology.bottleneckBandwidthMbps("WEB1", "DB1"), 0.0001);
        assertEquals(1_000.0, topology.bottleneckBandwidthMbps("R1", "SW-Core"), 0.0001);
    }

    @Test
    void indexesNodesBySecurityZone() {
        assertEquals(List.of("LB1", "SW-DMZ", "WEB1", "WEB2"), topology.nodeIds("DMZ"));
        assertEquals("DB1", topology.node("DB1").nodeId());
        assertThrows(IllegalArgumentException.class, () -> topology.node("NOPE"));
    }
}
