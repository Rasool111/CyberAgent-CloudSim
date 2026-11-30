package com.cyberagent.cloudsim.datacenter;

import com.cyberagent.cloudsim.config.VmConfig;
import org.cloudsimplus.vms.network.NetworkVm;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class VmCatalog {
    private final List<NetworkVm> vms;
    private final Map<Integer, VmConfig> configsById;
    private final Map<String, List<NetworkVm>> vmsByRole;
    private final Map<String, Integer> roleCursor = new LinkedHashMap<>();

    public VmCatalog(final List<NetworkVm> vms, final List<VmConfig> configs) {
        this.vms = List.copyOf(vms);
        this.configsById = new LinkedHashMap<>();
        configs.forEach(config -> configsById.put(config.vmId(), config));
        this.vmsByRole = new LinkedHashMap<>();
        for (NetworkVm vm : vms) {
            final VmConfig config = configsById.get((int) vm.getId());
            if (config == null) {
                throw new IllegalArgumentException("No configuration for VM " + vm.getId());
            }
            vmsByRole.computeIfAbsent(config.role(), ignored -> new java.util.ArrayList<>()).add(vm);
        }
    }

    public List<NetworkVm> vms() {
        return vms;
    }

    public VmConfig config(final NetworkVm vm) {
        return configsById.get((int) vm.getId());
    }

    public VmConfig config(final int vmId) {
        return configsById.get(vmId);
    }

    public NetworkVm nextForRole(final String role) {
        List<NetworkVm> candidates = vmsByRole.get(role);
        if (candidates == null || candidates.isEmpty()) {
            candidates = vmsByRole.getOrDefault("API", vms);
        }
        final int cursor = roleCursor.getOrDefault(role, 0);
        final NetworkVm vm = candidates.get(cursor % candidates.size());
        roleCursor.put(role, cursor + 1);
        return vm;
    }

    public String roleOf(final NetworkVm vm) {
        return config(vm).role();
    }

    public String nameOf(final NetworkVm vm) {
        return config(vm).name();
    }
}
