package com.cyberagent.cloudsim.cost;

public record CostBreakdown(
        double cpuCost,
        double memoryCost,
        double storageCost,
        double bandwidthCost,
        double platformCost) {

    public double total() {
        return cpuCost + memoryCost + storageCost + bandwidthCost + platformCost;
    }

    public CostBreakdown plus(final CostBreakdown other) {
        return new CostBreakdown(
                cpuCost + other.cpuCost,
                memoryCost + other.memoryCost,
                storageCost + other.storageCost,
                bandwidthCost + other.bandwidthCost,
                platformCost + other.platformCost);
    }
}
