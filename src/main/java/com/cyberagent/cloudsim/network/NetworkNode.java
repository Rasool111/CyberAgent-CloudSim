package com.cyberagent.cloudsim.network;

import org.cloudsimplus.core.CloudSimEntity;
import org.cloudsimplus.core.events.SimEvent;

import java.util.List;

/**
 * A real CloudSim Plus {@link org.cloudsimplus.core.SimEntity} that represents
 * a logical company network device which CloudSim does not provide as a
 * dedicated class (router, firewall, load balancer or service server).
 *
 * The entity is registered with the simulation, receives a positive id and is
 * mapped into the BRITE control-plane topology, so configured link delays are
 * applied to events sent through it. Server nodes additionally record the VM
 * ids they represent; packet forwarding itself is performed by the supported
 * CloudSim Plus switch fabric.
 */
public final class NetworkNode extends CloudSimEntity {
    private final String logicalId;
    private final List<Integer> vmIds;

    public NetworkNode(final org.cloudsimplus.core.Simulation simulation, final String logicalId, final String name) {
        this(simulation, logicalId, name, List.of());
    }

    public NetworkNode(
            final org.cloudsimplus.core.Simulation simulation,
            final String logicalId,
            final String name,
            final List<Integer> vmIds) {
        super(simulation);
        this.logicalId = logicalId;
        this.vmIds = List.copyOf(vmIds);
        setName(name);
    }

    @Override
    protected void startInternal() {
        // Control-plane endpoints have no application events of their own;
        // they exist as registered SimEntities for topology delay calculation.
    }

    @Override
    public void processEvent(final SimEvent event) {
        // No forwarding logic is required: CloudSim Plus applies topology delay
        // when a sender targets any entity mapped in BriteNetworkTopology.
    }

    public String logicalId() {
        return logicalId;
    }

    public List<Integer> vmIds() {
        return vmIds;
    }

    @Override
    public String toString() {
        return getName();
    }
}
