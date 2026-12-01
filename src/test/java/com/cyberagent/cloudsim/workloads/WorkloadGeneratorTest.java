package com.cyberagent.cloudsim.workloads;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkloadGeneratorTest {
    private final AppConfig config = ConfigLoader.loadDefault();
    private final CloudletGenerator generator = new CloudletGenerator(config);

    @Test
    void generatesTheExactScenarioVolumes() {
        final Map<String, WorkloadScenario> scenarios = generator.generateAll();
        assertEquals(1_000, scenarios.get("normal").requests().size());
        assertEquals(3_000, scenarios.get("high").requests().size());
        assertEquals(5_000, scenarios.get("peak").requests().size());
    }

    @Test
    void isDeterministicForTheConfiguredSeed() {
        final WorkloadScenario first = generator.generate(config.scenario("normal"));
        final WorkloadScenario second = new CloudletGenerator(config).generate(config.scenario("normal"));
        assertEquals(first.requests(), second.requests());
        assertNotEquals(first.requests(), generator.generate(config.scenario("high")).requests());
    }

    @Test
    void guaranteesEveryTaskCategoryAndDepartment() {
        final WorkloadScenario scenario = generator.generate(config.scenario("normal"));
        assertEquals(config.workloadProfiles().size(), scenario.taskDistribution().size());
        assertEquals(config.organizationalUnits().size(), scenario.departmentDistribution().size());
        for (var profile : config.workloadProfiles()) {
            assertTrue(scenario.taskDistribution().containsKey(profile.taskType()),
                    () -> "missing task category " + profile.taskType());
        }
    }

    @Test
    void keepsIdentifiersUsersAndRolesValid() {
        final WorkloadScenario scenario = generator.generate(config.scenario("normal"));
        assertEquals(scenario.requests().size(),
                new HashSet<>(scenario.requests().stream().map(WorkloadSpec::id).toList()).size());
        final var vmRoles = config.vms().stream().map(v -> v.role()).collect(java.util.stream.Collectors.toSet());
        for (WorkloadSpec request : scenario.requests()) {
            assertTrue(request.id() > 0);
            assertTrue(request.lengthMi() > 0);
            assertTrue(request.pes() >= 1 && request.pes() <= 4);
            assertTrue(request.activeUser() >= 1 && request.activeUser() <= 50);
            assertTrue(vmRoles.contains(request.targetRole()));
            assertTrue(request.inputMb() >= 0);
            assertTrue(request.outputMb() >= 0);
        }
    }
}
