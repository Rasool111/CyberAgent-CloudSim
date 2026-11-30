package com.cyberagent.cloudsim.config;

public record NetworkNodeSpec(
        String nodeId,
        String name,
        String type,
        String securityZone,
        String simulationMapping,
        String responsibility) {
}
