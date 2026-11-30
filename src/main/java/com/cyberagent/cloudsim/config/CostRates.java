package com.cyberagent.cloudsim.config;

/**
 * Illustrative cost rates. Units are documented explicitly so that the report
 * never presents them as a real provider's published prices.
 */
public record CostRates(
        double cpuPerMi,
        double memoryPerMbSecond,
        double storagePerGbHour,
        double bandwidthPerMb,
        double vmPlatformPerSecond) {
}
