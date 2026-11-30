package com.cyberagent.cloudsim.config;

public record HostConfig(
        int count,
        int pes,
        long mipsPerPe,
        long ramMb,
        long storageMb,
        long bwMbps) {

    public double totalMipsPerHost() {
        return pes * (double) mipsPerPe;
    }

    public double totalClusterMips() {
        return count * totalMipsPerHost();
    }

    public long totalRamMb() {
        return count * ramMb;
    }

    public long totalStorageMb() {
        return count * storageMb;
    }
}
