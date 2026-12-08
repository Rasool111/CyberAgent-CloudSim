package com.cyberagent.cloudsim.network;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import com.cyberagent.cloudsim.datacenter.VmCatalog;
import com.cyberagent.cloudsim.datacenter.VmFactory;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;
import com.cyberagent.cloudsim.workloads.CloudletGenerator;
import com.cyberagent.cloudsim.workloads.WorkloadScenario;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.cloudlets.network.CloudletExecutionTask;
import org.cloudsimplus.cloudlets.network.CloudletReceiveTask;
import org.cloudsimplus.cloudlets.network.CloudletSendTask;
import org.cloudsimplus.cloudlets.network.NetworkCloudlet;
import org.cloudsimplus.vms.network.NetworkVm;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkWorkloadBuilderTest {

    @Test
    void spaceSharedSafeWorkloadNeverBlocksOnAReceiveTask() {
        final AppConfig config = ConfigLoader.loadDefault();
        final List<NetworkVm> vms = VmFactory.create(config.vms(), SchedulingPolicyType.SPACE_SHARED);
        final WorkloadScenario scenario = new CloudletGenerator(config)
                .generate(config.scenario("normal"));
        final List<Cloudlet> cloudlets = NetworkWorkloadBuilder.build(
                scenario, new VmCatalog(vms, config.vms()));

        for (Cloudlet cloudlet : cloudlets) {
            final NetworkCloudlet networkCloudlet = (NetworkCloudlet) cloudlet;
            assertFalse(networkCloudlet.getTasks().stream().anyMatch(CloudletReceiveTask.class::isInstance),
                    "a receive task can hold a SpaceShared PE forever and create a cross-VM deadlock");
            assertTrue(networkCloudlet.getTasks().stream().anyMatch(CloudletSendTask.class::isInstance),
                    "every cloudlet must still send measured network traffic");
            assertTrue(networkCloudlet.getTasks().stream().anyMatch(CloudletExecutionTask.class::isInstance),
                    "every cloudlet must still execute its configured MI");
        }
    }
}
