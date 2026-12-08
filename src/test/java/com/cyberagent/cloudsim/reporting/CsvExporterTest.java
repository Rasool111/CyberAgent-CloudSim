package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.company.CompanyFactory;
import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import com.cyberagent.cloudsim.config.ScenarioConfig;
import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.scheduling.AllocationPolicyType;
import com.cyberagent.cloudsim.scheduling.SchedulingPolicyType;
import com.cyberagent.cloudsim.simulation.SimulationRunner;
import com.cyberagent.cloudsim.util.CsvUtils;
import com.cyberagent.cloudsim.workloads.CloudletGenerator;
import com.cyberagent.cloudsim.workloads.WorkloadScenarios;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvExporterTest {
    @TempDir
    Path tempDir;

    @Test
    void writesAllRequiredCsvFilesWithMeasuredRows() throws Exception {
        final AppConfig config = ConfigLoader.loadDefault();
        final var scenario = new CloudletGenerator(config)
                .generate(new ScenarioConfig("normal", "CSV", 20, 60));
        final ExperimentResult result = new SimulationRunner(config).run(
                new ExperimentDefinition("normal", "CSV", AllocationPolicyType.FIRST_FIT,
                        SchedulingPolicyType.TIME_SHARED), scenario);
        new CsvExporter(config, tempDir).exportAll(List.of(result), CompanyFactory.create(config),
                new WorkloadScenarios(config).all());

        final List<List<String>> cloudlets = CsvUtils.read(tempDir.resolve("normal-load.csv"));
        assertEquals(61, cloudlets.size());
        assertEquals(List.of("CloudletId", "VMId", "HostId", "StartTime", "FinishTime",
                "ExecutionTime", "Cost", "Status"), cloudlets.get(0).subList(0, 8));
        assertEquals(17, cloudlets.get(0).size());
        assertEquals("CostSemantics", cloudlets.get(0).get(16));
        for (List<String> row : cloudlets.subList(1, cloudlets.size())) {
            assertEquals(17, row.size());
            assertEquals("DIRECT_CPU_BANDWIDTH_USD", row.get(16));
            assertFalse(row.get(0).isBlank());
            assertTrue(Long.parseLong(row.get(1)) > 0);
            assertTrue(Long.parseLong(row.get(2)) >= 0);
            assertTrue(Double.parseDouble(row.get(6)) > 0);
            assertEquals("SUCCESS", row.get(7));
            assertTrue(row.get(8).startsWith("EXP-"));
            assertEquals("normal", row.get(9));
            assertFalse(row.get(11).isBlank());
            assertTrue(Double.parseDouble(row.get(12)) >= 0);
        }
        assertEquals(61, CsvUtils.read(tempDir.resolve("all-cloudlet-results.csv")).size());
        assertEquals(1, CsvUtils.read(tempDir.resolve("high-load.csv")).size());
        assertEquals(1, CsvUtils.read(tempDir.resolve("peak-load.csv")).size());
        assertEquals(2, CsvUtils.read(tempDir.resolve("performance-comparison.csv")).size());
        assertEquals(2, CsvUtils.read(tempDir.resolve("cost-comparison.csv")).size());
        assertEquals(5, CsvUtils.read(tempDir.resolve("host-utilization.csv")).size());
        assertEquals(13, CsvUtils.read(tempDir.resolve("vm-placement.csv")).size());
        assertEquals(10, CsvUtils.read(tempDir.resolve("departments.csv")).size());
        assertEquals(51, CsvUtils.read(tempDir.resolve("employees.csv")).size());
        assertEquals(15, CsvUtils.read(tempDir.resolve("network-topology.csv")).size());
        assertTrue(CsvUtils.read(tempDir.resolve("workload-distribution.csv")).size() > 1);
        assertTrue(java.nio.file.Files.isRegularFile(
                tempDir.resolve("experiments").resolve(result.metrics().experimentId()).resolve("cloudlets.csv")));
        assertTrue(java.nio.file.Files.isRegularFile(tempDir.resolve("README.md")));
    }
}
