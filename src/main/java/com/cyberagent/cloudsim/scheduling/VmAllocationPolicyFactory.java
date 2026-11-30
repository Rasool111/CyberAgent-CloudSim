package com.cyberagent.cloudsim.scheduling;

import org.cloudsimplus.allocationpolicies.VmAllocationPolicy;

public final class VmAllocationPolicyFactory {
    private VmAllocationPolicyFactory() {
    }

    public static VmAllocationPolicy create(final AllocationPolicyType type) {
        return switch (type) {
            case FIRST_FIT -> new FirstFitAllocation();
            case BEST_FIT -> new BestFitAllocation();
            case WORST_FIT -> new WorstFitAllocation();
        };
    }
}
