package com.cyberagent.cloudsim.config;

public record VmConfig(
        int vmId,
        String name,
        String role,
        int pes,
        long mipsPerPe,
        long ramMb,
        long storageMb,
        long bwMbps,
        String description) {

    public double totalMips() {
        return pes * (double) mipsPerPe;
    }
}
