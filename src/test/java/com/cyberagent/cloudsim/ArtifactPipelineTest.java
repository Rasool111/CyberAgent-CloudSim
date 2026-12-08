package com.cyberagent.cloudsim;

import com.cyberagent.cloudsim.company.Company;
import com.cyberagent.cloudsim.company.CompanyFactory;
import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import com.cyberagent.cloudsim.reporting.ArtifactPipeline;
import com.cyberagent.cloudsim.reporting.ChromePdfRenderer;
import com.cyberagent.cloudsim.workloads.WorkloadScenarios;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArtifactPipelineTest {
    @TempDir
    Path tempDir;

    @Test
    void generatesEveryRequiredArtifactAndManifest() throws Exception {
        final AppConfig config = ConfigLoader.loadDefault();
        final Company company = CompanyFactory.create(config);
        final WorkloadScenarios scenarios = new WorkloadScenarios(config);
        final var results = TestFixtures.sampleResults();

        final ArtifactPipeline.PipelineManifest manifest = new ArtifactPipeline().generate(
                config, company, results, scenarios.all(), tempDir, true);

        for (String csv : List.of("normal-load.csv", "high-load.csv", "peak-load.csv",
                "performance-comparison.csv", "cost-comparison.csv", "host-utilization.csv",
                "vm-placement.csv", "all-cloudlet-results.csv", "cost-per-vm.csv",
                "baseline-vs-optimized.csv", "vm-configuration-comparison.csv")) {
            assertTrue(Files.isRegularFile(tempDir.resolve(csv)), () -> "Missing CSV: " + csv);
        }
        assertEquals(14, manifest.charts().size());
        assertEquals(9, manifest.diagrams().size());
        assertTrue(Files.isRegularFile(manifest.englishHtml()));
        assertTrue(Files.isRegularFile(manifest.arabicHtml()));
        assertTrue(Files.isRegularFile(tempDir.resolve("artifact-manifest.json")));
        final String json = Files.readString(tempDir.resolve("artifact-manifest.json"));
        assertTrue(json.contains("charts/makespan-by-policy.png"));
        assertTrue(json.contains("html"));
        assertTrue(json.contains("sha256"));

        if (new ChromePdfRenderer().isAvailable()) {
            assertTrue(manifest.englishPdf() != null && Files.isRegularFile(manifest.englishPdf()));
            assertTrue(manifest.arabicPdf() != null && Files.isRegularFile(manifest.arabicPdf()));
        }
    }
}
