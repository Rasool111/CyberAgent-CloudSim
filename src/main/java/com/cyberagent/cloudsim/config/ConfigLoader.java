package com.cyberagent.cloudsim.config;

import com.cyberagent.cloudsim.util.CsvUtils;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/** Loads and validates all externally editable CyberAgent project configuration. */
public final class ConfigLoader {
    private static final Set<String> REQUIRED_DEPARTMENTS = Set.of(
            "D01", "D02", "D03", "D04", "D05", "D06", "D07", "D08", "D09");
    private static final Set<String> REQUIRED_NODES = Set.of(
            "R1", "FW1", "SW-Core", "SW-DMZ", "SW-LAN", "LB1", "WEB1", "WEB2",
            "API1", "API2", "DB1", "DB2", "ST1", "MON1");
    private static final Set<String> REQUIRED_SCENARIOS = Set.of("normal", "high", "peak");

    private ConfigLoader() {
    }

    public static AppConfig loadDefault() {
        return load(resolveConfigDirectory());
    }

    public static Path resolveConfigDirectory() {
        final String configured = System.getProperty("cyberagent.config", System.getenv().getOrDefault("CYBERAGENT_CONFIG", "config"));
        final Path path = Path.of(configured).toAbsolutePath().normalize();
        if (!Files.isDirectory(path)) {
            throw new ConfigException("Configuration directory not found: " + path
                    + ". Run from the project root or set -Dcyberagent.config=/path/to/config");
        }
        return path;
    }

    public static AppConfig load(final Path configDir) {
        final Properties p = loadProperties(configDir.resolve("application.properties"));
        final List<DepartmentConfig> organizationalUnits = loadDepartments(configDir.resolve("departments.csv"));
        final List<VmConfig> vms = loadVms(configDir.resolve("vms.csv"));
        final List<NetworkNodeSpec> nodes = loadNetworkNodes(configDir.resolve("network-nodes.csv"));
        final List<NetworkLinkSpec> links = loadNetworkLinks(configDir.resolve("network-links.csv"));
        final List<WorkloadProfile> profiles = loadWorkloadProfiles(configDir.resolve("workload-profiles.csv"));

        final HostConfig host = new HostConfig(
                intProp(p, "host.count"),
                intProp(p, "host.pes"),
                longProp(p, "host.mipsPerPe"),
                longProp(p, "host.ramMb"),
                longProp(p, "host.storageMb"),
                longProp(p, "host.bwMbps"));

        final CostRates rates = new CostRates(
                doubleProp(p, "cost.cpuPerMi"),
                doubleProp(p, "cost.memoryPerMbSecond"),
                doubleProp(p, "cost.storagePerGbHour"),
                doubleProp(p, "cost.bandwidthPerMb"),
                doubleProp(p, "cost.vmPlatformPerSecond"));

        final Map<String, ScenarioConfig> scenarios = new LinkedHashMap<>();
        for (String id : List.of("normal", "high", "peak")) {
            scenarios.put(id, new ScenarioConfig(
                    id,
                    switch (id) {
                        case "normal" -> "Normal Load";
                        case "high" -> "High Load";
                        default -> "Peak Load";
                    },
                    intProp(p, "scenario." + id + ".users"),
                    intProp(p, "scenario." + id + ".cloudlets")));
        }

        final AppConfig config = new AppConfig(
                p.getProperty("company.name", "CyberAgent Technologies").trim(),
                p.getProperty("company.shortName", "CyberAgent").trim(),
                p.getProperty("company.industry", "").trim(),
                required(p, "company.type"),
                required(p, "company.businessModel"),
                required(p, "company.teams"),
                required(p, "company.services"),
                intProp(p, "company.employees"),
                intProp(p, "company.departments"),
                p.getProperty("company.slogan", "").trim(),
                longProp(p, "simulation.seed"),
                configDir,
                host,
                rates,
                scenarios,
                organizationalUnits,
                vms,
                nodes,
                links,
                p.getProperty("network.externalNode", "Internet").trim(),
                profiles,
                p.getProperty("report.institution", "").trim(),
                p.getProperty("report.currency", "USD").trim());

        validate(config);
        return config;
    }

    private static Properties loadProperties(final Path path) {
        if (!Files.isRegularFile(path)) {
            throw new ConfigException("Missing properties file: " + path);
        }
        final Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new ConfigException("Cannot read " + path, e);
        }
        return properties;
    }

    private static List<DepartmentConfig> loadDepartments(final Path path) {
        final List<List<String>> rows = readCsv(path);
        final List<DepartmentConfig> result = new ArrayList<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 7) {
                throw new ConfigException("Invalid department row in " + path + ": " + row);
            }
            result.add(new DepartmentConfig(
                    row.get(0), row.get(1), row.get(2), Integer.parseInt(row.get(3)),
                    row.get(4), row.get(5), row.get(6)));
        }
        return result;
    }

    private static List<VmConfig> loadVms(final Path path) {
        final List<List<String>> rows = readCsv(path);
        final List<VmConfig> result = new ArrayList<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 9) {
                throw new ConfigException("Invalid VM row in " + path + ": " + row);
            }
            result.add(new VmConfig(
                    Integer.parseInt(row.get(0)),
                    row.get(1),
                    row.get(2),
                    Integer.parseInt(row.get(3)),
                    Long.parseLong(row.get(4)),
                    Long.parseLong(row.get(5)),
                    Long.parseLong(row.get(6)),
                    Long.parseLong(row.get(7)),
                    row.get(8)));
        }
        return result;
    }

    private static List<NetworkNodeSpec> loadNetworkNodes(final Path path) {
        final List<List<String>> rows = readCsv(path);
        final List<NetworkNodeSpec> result = new ArrayList<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 6) {
                throw new ConfigException("Invalid network node row in " + path + ": " + row);
            }
            result.add(new NetworkNodeSpec(row.get(0), row.get(1), row.get(2), row.get(3), row.get(4), row.get(5)));
        }
        return result;
    }

    private static List<NetworkLinkSpec> loadNetworkLinks(final Path path) {
        final List<List<String>> rows = readCsv(path);
        final List<NetworkLinkSpec> result = new ArrayList<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 5) {
                throw new ConfigException("Invalid network link row in " + path + ": " + row);
            }
            result.add(new NetworkLinkSpec(
                    row.get(0), row.get(1), Double.parseDouble(row.get(2)), Double.parseDouble(row.get(3)), row.get(4)));
        }
        return result;
    }

    private static List<WorkloadProfile> loadWorkloadProfiles(final Path path) {
        final List<List<String>> rows = readCsv(path);
        final List<WorkloadProfile> result = new ArrayList<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            result.add(WorkloadProfile.fromCsvRow(row));
        }
        return result;
    }

    private static List<List<String>> readCsv(final Path path) {
        if (!Files.isRegularFile(path)) {
            throw new ConfigException("Missing CSV file: " + path);
        }
        try {
            return CsvUtils.read(path);
        } catch (IOException e) {
            throw new ConfigException("Cannot read " + path, e);
        }
    }

    private static int intProp(final Properties p, final String key) {
        return Integer.parseInt(required(p, key));
    }

    private static long longProp(final Properties p, final String key) {
        return Long.parseLong(required(p, key));
    }

    private static double doubleProp(final Properties p, final String key) {
        return Double.parseDouble(required(p, key));
    }

    private static String required(final Properties p, final String key) {
        final String value = p.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new ConfigException("Missing required property: " + key);
        }
        return value.trim();
    }

    static void validate(final AppConfig config) {
        if (config.companyType().isBlank() || config.businessModel().isBlank()
                || config.teams().isBlank() || config.services().isBlank()) {
            throw new ConfigException("Company type, business model, teams and services are required");
        }
        if (config.organizationalUnits().size() != 9) {
            throw new ConfigException("The supplied headcount table defines 9 organizational units");
        }
        if (config.departmentCount() != 8) {
            throw new ConfigException("Exactly 8 departments are required, found " + config.departmentCount());
        }
        if (config.organizationalUnits().stream().filter(DepartmentConfig::isExecutiveOffice).count() != 1) {
            throw new ConfigException("Exactly one executive management office is required");
        }
        if (!config.organizationalUnits().stream().map(DepartmentConfig::id).collect(Collectors.toSet()).equals(REQUIRED_DEPARTMENTS)) {
            throw new ConfigException("Organizational unit identifiers must be D01..D09");
        }
        if (config.totalEmployees() != 50 || config.declaredEmployees() != 50) {
            throw new ConfigException("Exactly 50 employees are required, found " + config.totalEmployees());
        }
        if (config.declaredDepartments() != 8) {
            throw new ConfigException("The declared department count must be 8");
        }
        if (config.host().count() != 4) {
            throw new ConfigException("Exactly 4 hosts are required, found " + config.host().count());
        }
        if (config.vms().size() != 12) {
            throw new ConfigException("Exactly 12 VMs are required, found " + config.vms().size());
        }
        if (config.totalVCpus() != 72) {
            throw new ConfigException("VM vCPU total must be 72, found " + config.totalVCpus());
        }
        if (config.totalVmRamMb() != 184L * 1024L) {
            throw new ConfigException("VM RAM total must be 184 GB, found " + config.totalVmRamMb() + " MB");
        }
        if (config.networkNodes().size() != 14) {
            throw new ConfigException("Exactly 14 logical network nodes are required, found " + config.networkNodes().size());
        }
        if (!config.networkNodes().stream().map(NetworkNodeSpec::nodeId).collect(Collectors.toSet()).equals(REQUIRED_NODES)) {
            throw new ConfigException("Network node identifiers do not match the mandatory topology");
        }
        if (config.networkLinks().size() != 14) {
            throw new ConfigException("Exactly 14 required company network links are expected, found " + config.networkLinks().size());
        }
        if (!config.scenarios().keySet().equals(REQUIRED_SCENARIOS)) {
            throw new ConfigException("Exactly three scenarios are required: normal, high, peak");
        }
        if (config.scenarios().get("normal").cloudletCount() != 1000
                || config.scenarios().get("high").cloudletCount() != 3000
                || config.scenarios().get("peak").cloudletCount() != 5000) {
            throw new ConfigException("Scenario cloudlet counts must be 1000, 3000 and 5000");
        }
        if (config.workloadProfiles().isEmpty()) {
            throw new ConfigException("At least one workload profile is required");
        }
        final Set<String> deptIds = config.organizationalUnits().stream().map(DepartmentConfig::id).collect(Collectors.toSet());
        for (WorkloadProfile profile : config.workloadProfiles()) {
            if (!deptIds.contains(profile.departmentId())) {
                throw new ConfigException("Workload profile references unknown department " + profile.departmentId());
            }
            if (profile.minMi() <= 0 || profile.maxMi() < profile.minMi() || profile.pes() <= 0) {
                throw new ConfigException("Invalid workload profile: " + profile.taskType());
            }
        }
        if (config.host().totalMipsPerHost() <= 0 || config.host().ramMb() <= 0 || config.host().bwMbps() <= 0) {
            throw new ConfigException("Host resources must be positive");
        }
        if (config.costRates().cpuPerMi() <= 0 || config.costRates().memoryPerMbSecond() <= 0
                || config.costRates().storagePerGbHour() <= 0 || config.costRates().bandwidthPerMb() <= 0
                || config.costRates().vmPlatformPerSecond() <= 0) {
            throw new ConfigException("All cost rates must be positive");
        }
        final Set<Integer> vmIds = config.vms().stream().map(VmConfig::vmId).collect(Collectors.toSet());
        if (vmIds.size() != 12 || !vmIds.containsAll(java.util.stream.IntStream.rangeClosed(1, 12).boxed().toList())) {
            throw new ConfigException("VM IDs must be unique and cover 1..12");
        }
        if (config.totalVmRamMb() > config.host().totalRamMb()) {
            throw new ConfigException("VM RAM exceeds physical host RAM");
        }
        if (config.vms().stream().mapToLong(VmConfig::storageMb).sum() > config.host().totalStorageMb()) {
            throw new ConfigException("VM storage exceeds physical host storage");
        }
        final int totalVmPes = config.totalVCpus();
        final int totalHostPes = config.host().count() * config.host().pes();
        if (totalVmPes > totalHostPes) {
            throw new ConfigException("VM vCPUs exceed physical processing elements");
        }
        for (NetworkLinkSpec link : config.networkLinks()) {
            final boolean sourceKnown = REQUIRED_NODES.contains(link.source()) || link.source().equalsIgnoreCase(config.externalNetworkNode());
            final boolean targetKnown = REQUIRED_NODES.contains(link.target()) || link.target().equalsIgnoreCase(config.externalNetworkNode());
            if (!sourceKnown || !targetKnown) {
                throw new ConfigException("Unknown network link endpoint: " + link.source() + " -> " + link.target());
            }
            if (link.bandwidthMbps() <= 0 || link.delayMs() < 0) {
                throw new ConfigException("Invalid network link values: " + link);
            }
        }
        final Set<String> channelCsvRoles = config.workloadProfiles().stream()
                .flatMap(profile -> profile.targetRoles().stream()).collect(Collectors.toSet());
        final Set<String> vmRoles = config.vms().stream().map(VmConfig::role).collect(Collectors.toSet());
        for (String role : channelCsvRoles) {
            if (!vmRoles.contains(role)) {
                throw new ConfigException("Workload target role has no VM: " + role);
            }
        }
        if (!config.currency().equalsIgnoreCase("USD")) {
            throw new ConfigException("This build expects USD as the configured currency");
        }
        if (config.seed() == 0) {
            throw new ConfigException("A non-zero deterministic simulation seed is required");
        }
        // Preserve a readable error if a locale-dependent parser ever changes.
        Locale.setDefault(Locale.US);
    }
}
