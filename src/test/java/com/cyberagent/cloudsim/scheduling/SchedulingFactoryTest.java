package com.cyberagent.cloudsim.scheduling;

import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import org.junit.jupiter.api.Test;
import org.cloudsimplus.schedulers.cloudlet.CloudletSchedulerSpaceShared;
import org.cloudsimplus.schedulers.cloudlet.CloudletSchedulerTimeShared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchedulingFactoryTest {
    @Test
    void createsBothRequiredCloudletSchedulers() {
        assertInstanceOf(CloudletSchedulerTimeShared.class,
                CloudletSchedulerFactory.create(SchedulingPolicyType.TIME_SHARED));
        assertInstanceOf(CloudletSchedulerSpaceShared.class,
                CloudletSchedulerFactory.create(SchedulingPolicyType.SPACE_SHARED));
    }

    @Test
    void createsAllThreeRequiredAllocationPolicies() {
        assertInstanceOf(FirstFitAllocation.class, VmAllocationPolicyFactory.create(AllocationPolicyType.FIRST_FIT));
        assertInstanceOf(BestFitAllocation.class, VmAllocationPolicyFactory.create(AllocationPolicyType.BEST_FIT));
        assertInstanceOf(WorstFitAllocation.class, VmAllocationPolicyFactory.create(AllocationPolicyType.WORST_FIT));
    }

    @Test
    void buildsStableExperimentIdentifiers() {
        final ExperimentDefinition definition = new ExperimentDefinition(
                "normal", "Normal Load", AllocationPolicyType.BEST_FIT, SchedulingPolicyType.SPACE_SHARED);
        assertEquals("EXP-NORMAL-BF-SS", definition.experimentId());
        assertTrue(AllocationPolicyType.FIRST_FIT.label().startsWith("First"));
        assertEquals("WF", AllocationPolicyType.WORST_FIT.code());
    }
}
