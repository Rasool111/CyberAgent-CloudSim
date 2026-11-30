package com.cyberagent.cloudsim.scheduling;

public enum AllocationPolicyType {
    FIRST_FIT("FirstFit", "FF"),
    BEST_FIT("BestFit", "BF"),
    WORST_FIT("WorstFit", "WF");

    private final String label;
    private final String code;

    AllocationPolicyType(final String label, final String code) {
        this.label = label;
        this.code = code;
    }

    public String label() {
        return label;
    }

    public String code() {
        return code;
    }
}
