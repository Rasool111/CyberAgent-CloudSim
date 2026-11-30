package com.cyberagent.cloudsim.config;

public record NetworkLinkSpec(
        String source,
        String target,
        double bandwidthMbps,
        double delayMs,
        String securityBoundary) {
}
