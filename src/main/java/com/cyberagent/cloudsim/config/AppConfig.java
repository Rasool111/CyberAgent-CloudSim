package com.cyberagent.cloudsim.config;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public record AppConfig(
        String companyName,
        String companyShortName,
        String industry,
        String companyType,
        String businessModel,
        String teams,
        String services,
        int declaredEmployees,
        int declaredDepartments,
        String slogan,
        long seed,
        Path configDirectory,
        HostConfig host,
        CostRates costRates,
        Map<String, ScenarioConfig> scenarios,
        List<DepartmentConfig> organizationalUnits,
        List<VmConfig> vms,
        List<NetworkNodeSpec> networkNodes,
        List<NetworkLinkSpec> networkLinks,
        String externalNetworkNode,
        List<WorkloadProfile> workloadProfiles,
        String reportInstitution,
        String currency) {

    public int totalEmployees() {
        return organizationalUnits.stream().mapToInt(DepartmentConfig::employeeCount).sum();
    }

    public List<DepartmentConfig> departments() {
        return organizationalUnits.stream().filter(DepartmentConfig::isDepartment).toList();
    }

    public DepartmentConfig executiveOffice() {
        return organizationalUnits.stream()
                .filter(DepartmentConfig::isExecutiveOffice)
                .findFirst()
                .orElseThrow(() -> new ConfigException("Executive office unit is required"));
    }

    public int departmentCount() {
        return departments().size();
    }

    public int totalVCpus() {
        return vms.stream().mapToInt(VmConfig::pes).sum();
    }

    public long totalVmRamMb() {
        return vms.stream().mapToLong(VmConfig::ramMb).sum();
    }

    public long totalVmStorageMb() {
        return vms.stream().mapToLong(VmConfig::storageMb).sum();
    }

    public ScenarioConfig scenario(final String id) {
        final ScenarioConfig scenario = scenarios.get(id);
        if (scenario == null) {
            throw new ConfigException("Unknown scenario: " + id);
        }
        return scenario;
    }
}
