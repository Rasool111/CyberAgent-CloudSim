package com.cyberagent.cloudsim.cost;

public record VmCost(
        int vmId,
        String vmName,
        String role,
        long hostId,
        int cloudlets,
        double cpuCost,
        double memoryCost,
        double storageCost,
        double bandwidthCost,
        double platformCost,
        double totalCost) {
}
