package com.cyberagent.cloudsim.network;

import org.cloudsimplus.core.SimEntityNullBase;

/**
 * A logical network device that is not itself a packet-forwarding CloudSim
 * switch (for example a router, firewall or load balancer). It is a real
 * SimEntity so CloudSim's topology engine can route events through it.
 */
public final class NetworkNode implements SimEntityNullBase {
    private final String name;

    public NetworkNode(final String name) {
        this.name = name;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public int compareTo(final org.cloudsimplus.core.SimEntity other) {
        return name.compareTo(other.getName());
    }

    @Override
    public String toString() {
        return name;
    }
}
