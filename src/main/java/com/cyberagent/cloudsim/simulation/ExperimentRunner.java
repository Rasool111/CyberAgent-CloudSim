package com.cyberagent.cloudsim.simulation;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.scheduling.AllocationPolicyType;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;
import com.cyberagent.cloudsim.workloads.WorkloadScenario;
import com.cyberagent.cloudsim.workloads.WorkloadScenarios;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/** Executes the complete 3 scenarios x 3 allocations x 2 schedulers matrix. */
public final class ExperimentRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(ExperimentRunner.class);
    private final AppConfig config;
    private final WorkloadScenarios scenarios;
    private final SimulationRunner simulationRunner;

    public ExperimentRunner(final AppConfig config) {
        this.config = config;
        this.scenarios = new WorkloadScenarios(config);
        this.simulationRunner = new SimulationRunner(config);
    }

    public List<ExperimentResult> runAll() {
        final List<ExperimentResult> results = new ArrayList<>();
        final Map<String, WorkloadScenario> workloads = scenarios.all();
        for (String scenarioId : List.of("normal", "high", "peak")) {
            final WorkloadScenario scenario = workloads.get(scenarioId);
            for (AllocationPolicyType allocation : EnumSet.allOf(AllocationPolicyType.class)) {
                for (SchedulingPolicyType scheduling : EnumSet.allOf(SchedulingPolicyType.class)) {
                    final ExperimentDefinition definition = new ExperimentDefinition(
                            scenario.configuration().id(),
                            scenario.configuration().label(),
                            allocation,
                            scheduling);
                    results.add(simulationRunner.run(definition, scenario));
                }
            }
        }
        if (results.size() != 18) {
            throw new IllegalStateException("Expected 18 experiments, produced " + results.size());
        }
        if (results.stream().map(r -> r.definition().experimentId()).distinct().count() != 18) {
            throw new IllegalStateException("Experiment IDs are not unique");
        }
        LOGGER.info("Completed {}/18 experiments", results.size());
        return List.copyOf(results);
    }

    public WorkloadScenarios scenarios() {
        return scenarios;
    }

    public AppConfig config() {
        return config;
    }
}
