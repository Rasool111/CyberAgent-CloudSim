package com.cyberagent.cloudsim;

import com.cyberagent.cloudsim.cost.CostBreakdown;
import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import com.cyberagent.cloudsim.metrics.ExperimentMetrics;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.metrics.HostUtilization;
import com.cyberagent.cloudsim.metrics.VmPlacement;
import com.cyberagent.cloudsim.scheduling.AllocationPolicyType;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Test-only deterministic result fixture. Never used by production code. */
public final class TestFixtures {
    private TestFixtures() {
    }

    public static List<ExperimentResult> sampleResults() {
        final List<ExperimentResult> results = new ArrayList<>();
        int index = 0;
        for (String scenario : List.of("normal", "high", "peak")) {
            for (AllocationPolicyType allocation : AllocationPolicyType.values()) {
                for (SchedulingPolicyType scheduling : SchedulingPolicyType.values()) {
                    index++;
                    results.add(sampleResult(scenario, allocation, scheduling, index));
                }
            }
        }
        return results;
    }

    public static ExperimentResult sampleResult(
            final String scenario,
            final AllocationPolicyType allocation,
            final SchedulingPolicyType scheduling,
            final int index) {
        final ExperimentDefinition definition = new ExperimentDefinition(
                scenario, scenario, allocation, scheduling);
        final int cloudlets = switch (scenario) {
            case "normal" -> 1000;
            case "high" -> 3000;
            default -> 5000;
        };
        final ExperimentMetrics metrics = new ExperimentMetrics(
                definition.experimentId(), scenario, allocation.label(), scheduling.label(),
                cloudlets, cloudlets, 0, 100.0,
                100 + index * 2.0, 0.8, 2880, 90_000 + index * 100.0,
                90.0 + index, 12_000.0, 12.0, 30.0 + index,
                60.0 + index, 2.0 + index * 0.02, 0.002 + index * 0.00001,
                5000, 1200, 20.5);
        final CostBreakdown cost = new CostBreakdown(
                1.0 + index * 0.1, 0.4, 0.2, 0.1, 0.3);
        final String[] vmNames = {
                "Web Server 1", "Web Server 2", "API Server 1", "API Server 2",
                "Database Primary", "Database Replica", "CI/CD Server", "Build Server",
                "Monitoring", "Storage Server", "QA Testing", "QA Automation"
        };
        final String[] vmRoles = {
                "WEB", "WEB", "API", "API", "DB_PRIMARY", "DB_REPLICA",
                "CICD", "BUILD", "MONITORING", "STORAGE", "QA", "QA_AUTOMATION"
        };
        final int[] vmPes = {4, 4, 8, 8, 8, 8, 8, 8, 4, 4, 4, 4};
        final int[] vmRam = {8192, 8192, 16384, 16384, 32768, 32768,
                16384, 16384, 8192, 16384, 8192, 8192};
        final List<VmPlacement> placements = new ArrayList<>();
        final List<HostUtilization> hosts = new ArrayList<>();
        for (int vm = 1; vm <= 12; vm++) {
            placements.add(new VmPlacement(
                    definition.experimentId(), scenario, vm, vmNames[vm - 1],
                    vmRoles[vm - 1],
                    (vm - 1) % 4, vmPes[vm - 1], vmRam[vm - 1], 40000,
                    allocation.label(), scheduling.label()));
        }
        for (int host = 0; host < 4; host++) {
            hosts.add(new HostUtilization(definition.experimentId(), scenario, host, 3,
                    50.0 + host + index, 40.0 + host, 10.0 + host, 25.0 + host,
                    320_000, 100_000 + index * 100.0, allocation.label(), scheduling.label()));
        }
        return new ExperimentResult(definition, metrics, cost, new LinkedHashMap<>(), List.of(),
                placements, hosts);
    }
}
