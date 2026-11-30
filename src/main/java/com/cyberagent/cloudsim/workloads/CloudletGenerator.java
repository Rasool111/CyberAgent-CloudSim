package com.cyberagent.cloudsim.workloads;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.DepartmentConfig;
import com.cyberagent.cloudsim.config.ScenarioConfig;
import com.cyberagent.cloudsim.config.WorkloadProfile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Deterministic department-aware workload generator. The same scenario seed
 * produces the same request specifications for every scheduling experiment.
 */
public final class CloudletGenerator {
    private final AppConfig config;
    private final Map<String, List<WorkloadProfile>> profilesByUnit;
    private final List<WeightedUnit> unitWeights;

    public CloudletGenerator(final AppConfig config) {
        this.config = config;
        this.profilesByUnit = new LinkedHashMap<>();
        for (WorkloadProfile profile : config.workloadProfiles()) {
            profilesByUnit.computeIfAbsent(profile.departmentId(), ignored -> new ArrayList<>()).add(profile);
        }
        final List<WeightedUnit> weights = new ArrayList<>();
        for (DepartmentConfig unit : config.organizationalUnits()) {
            if (profilesByUnit.containsKey(unit.id()) && unit.employeeCount() > 0) {
                weights.add(new WeightedUnit(unit.id(), unit.employeeCount()));
            }
        }
        weights.sort(Comparator.comparing(WeightedUnit::unitId));
        this.unitWeights = List.copyOf(weights);
    }

    public Map<String, WorkloadScenario> generateAll() {
        final Map<String, WorkloadScenario> scenarios = new LinkedHashMap<>();
        for (String id : List.of("normal", "high", "peak")) {
            scenarios.put(id, generate(config.scenario(id)));
        }
        return scenarios;
    }

    public WorkloadScenario generate(final ScenarioConfig scenario) {
        final long scenarioSeed = config.seed() * 31L + scenario.id().hashCode() * 1_000_003L;
        final Random random = new Random(scenarioSeed);
        final List<WorkloadSpec> requests = new ArrayList<>(scenario.cloudletCount());

        // Guarantee every declared task category appears in every scenario;
        // the remaining requests follow the employee-weighted distribution.
        final List<WorkloadProfile> allProfiles = config.workloadProfiles();
        for (int i = 0; i < scenario.cloudletCount(); i++) {
            final WorkloadProfile profile = i < allProfiles.size()
                    ? allProfiles.get(i)
                    : chooseProfile(random);
            requests.add(createSpec((long) i + 1, scenario, profile, random));
        }

        final WorkloadScenario result = new WorkloadScenario(scenario, List.copyOf(requests));
        validate(result);
        return result;
    }

    private WorkloadSpec createSpec(
            final long id,
            final ScenarioConfig scenario,
            final WorkloadProfile profile,
            final Random random) {
        final long length = profile.minMi()
                + (long) (random.nextDouble() * (profile.maxMi() - profile.minMi() + 1));
        final String targetRole = profile.targetRoles().get(random.nextInt(profile.targetRoles().size()));
        final int activeUser = 1 + random.nextInt(scenario.activeUsers());
        return new WorkloadSpec(
                id,
                scenario.id(),
                profile.departmentId(),
                profile.taskType(),
                length,
                profile.pes(),
                profile.inputMb(),
                profile.outputMb(),
                targetRole,
                activeUser,
                0.0);
    }

    private WorkloadProfile chooseProfile(final Random random) {
        final WeightedUnit unit = chooseUnit(random);
        final List<WorkloadProfile> profiles = profilesByUnit.get(unit.unitId());
        int totalWeight = profiles.stream().mapToInt(WorkloadProfile::weight).sum();
        int pick = random.nextInt(totalWeight);
        for (WorkloadProfile profile : profiles) {
            pick -= profile.weight();
            if (pick < 0) {
                return profile;
            }
        }
        return profiles.get(profiles.size() - 1);
    }

    private WeightedUnit chooseUnit(final Random random) {
        final int total = unitWeights.stream().mapToInt(WeightedUnit::weight).sum();
        int pick = random.nextInt(total);
        for (WeightedUnit unit : unitWeights) {
            pick -= unit.weight();
            if (pick < 0) {
                return unit;
            }
        }
        return unitWeights.get(unitWeights.size() - 1);
    }

    private void validate(final WorkloadScenario scenario) {
        if (scenario.requests().size() != scenario.configuration().cloudletCount()) {
            throw new IllegalStateException("Generated workload count does not match scenario");
        }
        if (scenario.requests().stream().map(WorkloadSpec::id).distinct().count() != scenario.requests().size()) {
            throw new IllegalStateException("Generated workload contains duplicate IDs");
        }
        if (scenario.requests().stream().anyMatch(r -> r.lengthMi() <= 0 || r.pes() <= 0 || r.targetRole().isBlank())) {
            throw new IllegalStateException("Generated workload contains an invalid request");
        }
        if (scenario.departmentDistribution().size() < profilesByUnit.size()) {
            throw new IllegalStateException("Not every department is represented in scenario " + scenario.configuration().id());
        }
        if (scenario.taskDistribution().size() != config.workloadProfiles().size()) {
            throw new IllegalStateException("Not every task type is represented in scenario " + scenario.configuration().id());
        }
    }

    private record WeightedUnit(String unitId, int weight) {
    }
}
