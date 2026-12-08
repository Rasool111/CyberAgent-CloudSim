package com.cyberagent.cloudsim.network;

import com.cyberagent.cloudsim.datacenter.VmCatalog;
import com.cyberagent.cloudsim.workloads.WorkloadScenario;
import com.cyberagent.cloudsim.workloads.WorkloadSpec;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.cloudlets.network.CloudletExecutionTask;
import org.cloudsimplus.cloudlets.network.CloudletSendTask;
import org.cloudsimplus.cloudlets.network.NetworkCloudlet;
import org.cloudsimplus.vms.network.NetworkVm;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the measured workload as real {@link NetworkCloudlet}s. Requests are
 * paired so every pair exchanges one request packet and one response packet
 * through the CloudSim Plus switch fabric while each cloudlet still executes
 * its own configured MI. The exported cloudlet count stays exactly equal to
 * the number of generated workload requests.
 *
 * <p>CloudSim Plus SpaceShared keeps a PE allocated while a
 * {@link NetworkCloudlet} is blocked in a receive task. A symmetric
 * request/response workload can therefore fill every PE with cloudlets waiting
 * for peers, and cross-VM circular waits can leave the simulation running
 * forever. To keep both TimeShared and SpaceShared experiments valid, every
 * cloudlet sends one measured packet and executes its own MI without blocking
 * on a receive task. The first cloudlet of each pair sends the request; the
 * second executes and sends the response. Both packets still traverse the
 * switch fabric, but no scheduler PE can be held by a missing packet.</p>
 */
public final class NetworkWorkloadBuilder {
    private NetworkWorkloadBuilder() {
    }

    public static List<Cloudlet> build(final WorkloadScenario scenario, final VmCatalog catalog) {
        final List<WorkloadSpec> specs = scenario.requests();
        final List<NetworkCloudlet> cloudlets = new ArrayList<>(specs.size());
        final List<NetworkVm> assignedVms = new ArrayList<>(specs.size());

        for (WorkloadSpec spec : specs) {
            final NetworkVm vm = catalog.nextForRole(spec.targetRole());
            final NetworkCloudlet cloudlet = new NetworkCloudlet((int) spec.id(), spec.lengthMi(), spec.pes());
            cloudlet.setFileSize(spec.inputMb());
            cloudlet.setOutputSize(spec.outputMb());
            cloudlet.setVm(vm);
            if (cloudlet.getVm() == null) {
                throw new IllegalStateException("Cloudlet " + cloudlet.getId() + " lost its assigned VM " + vm.getId());
            }
            cloudlets.add(cloudlet);
            assignedVms.add(vm);
        }

        final boolean[] paired = new boolean[cloudlets.size()];
        final List<NetworkCloudlet> clients = new ArrayList<>(cloudlets.size() / 2 + 1);
        final List<NetworkCloudlet> servers = new ArrayList<>(cloudlets.size() / 2 + 1);
        for (int i = 0; i < cloudlets.size(); i++) {
            if (paired[i]) {
                continue;
            }
            final int peer = findPeer(i, assignedVms, paired);
            if (peer < 0) {
                continue;
            }
            paired[i] = true;
            paired[peer] = true;
            addExchange(
                    cloudlets.get(i), specs.get(i),
                    cloudlets.get(peer), specs.get(peer));
            clients.add(cloudlets.get(i));
            servers.add(cloudlets.get(peer));
        }

        final List<Cloudlet> ordered = new ArrayList<>(cloudlets.size());
        ordered.addAll(clients);
        ordered.addAll(servers);
        return List.copyOf(ordered);
    }

    private static int findPeer(final int index, final List<NetworkVm> vms, final boolean[] paired) {
        for (int candidate = index + 1; candidate < vms.size(); candidate++) {
            if (!paired[candidate] && vms.get(candidate).getId() != vms.get(index).getId()) {
                return candidate;
            }
        }
        for (int candidate = index + 1; candidate < vms.size(); candidate++) {
            if (!paired[candidate]) {
                return candidate;
            }
        }
        return -1;
    }

    private static void addExchange(
            final NetworkCloudlet first,
            final WorkloadSpec firstSpec,
            final NetworkCloudlet second,
            final WorkloadSpec secondSpec) {
        final long requestBytes = Math.max(1, firstSpec.inputMb()) * 1_000_000L;
        final long responseBytes = Math.max(1, firstSpec.outputMb()) * 1_000_000L;

        final CloudletSendTask firstSend = new CloudletSendTask(0);
        firstSend.setMemory(1);
        first.addTask(firstSend);
        final CloudletExecutionTask firstExecution = new CloudletExecutionTask(1, firstSpec.lengthMi());
        firstExecution.setMemory(1);
        first.addTask(firstExecution);
        firstSend.addPacket(second, requestBytes);

        final CloudletExecutionTask secondExecution = new CloudletExecutionTask(0, secondSpec.lengthMi());
        secondExecution.setMemory(1);
        second.addTask(secondExecution);
        final CloudletSendTask secondSend = new CloudletSendTask(1);
        secondSend.setMemory(1);
        second.addTask(secondSend);
        secondSend.addPacket(first, responseBytes);
    }
}
