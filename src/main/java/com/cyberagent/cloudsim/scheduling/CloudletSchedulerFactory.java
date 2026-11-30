package com.cyberagent.cloudsim.scheduling;

import org.cloudsimplus.schedulers.cloudlet.CloudletScheduler;
import org.cloudsimplus.schedulers.cloudlet.CloudletSchedulerSpaceShared;
import org.cloudsimplus.schedulers.cloudlet.CloudletSchedulerTimeShared;

public final class CloudletSchedulerFactory {
    private CloudletSchedulerFactory() {
    }

    public static CloudletScheduler create(final SchedulingPolicyType type) {
        return switch (type) {
            case TIME_SHARED -> new CloudletSchedulerTimeShared();
            case SPACE_SHARED -> new CloudletSchedulerSpaceShared();
        };
    }
}
