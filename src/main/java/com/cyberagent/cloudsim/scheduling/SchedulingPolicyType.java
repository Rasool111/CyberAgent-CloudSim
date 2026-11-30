package com.cyberagent.cloudsim.scheduling;

public enum SchedulingPolicyType {
    TIME_SHARED("TimeShared", "TS"),
    SPACE_SHARED("SpaceShared", "SS");

    private final String label;
    private final String code;

    SchedulingPolicyType(final String label, final String code) {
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
