package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.company.Company;
import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.reporting.DiagramGenerator.DiagramOutput;
import com.cyberagent.cloudsim.workloads.WorkloadScenario;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * End-to-end artifact pipeline. The application and the integration test use
 * the exact same code path, so a successful test covers the delivery writer.
 */
public final class ArtifactPipeline {
    public record PipelineManifest(
            Path resultsDir,
            List<Path> csvFiles,
            List<Path> charts,
            List<DiagramOutput> diagrams,
            List<Path> screenshots,
            Path englishHtml,
            Path arabicHtml,
            Path englishPdf,
            Path arabicPdf,
            boolean pdfRendered,
            String pdfNote,
            List<Path> artifacts) {
    }

    public PipelineManifest generate(
            final AppConfig config,
            final Company company,
            final List<ExperimentResult> results,
            final Map<String, WorkloadScenario> scenarios,
            final Path resultsDir,
            final boolean renderPdf) throws IOException {
        if (results == null || results.size() != 18) {
            throw new IllegalArgumentException("The delivery pipeline requires exactly 18 experiment results");
        }
        Files.createDirectories(resultsDir);
        final Path chartsDir = resultsDir.resolve("charts");
        final Path diagramsDir = resultsDir.resolve("diagrams");
        final Path reportsDir = resultsDir.resolve("reports");
        Files.createDirectories(chartsDir);
        Files.createDirectories(diagramsDir);
        Files.createDirectories(reportsDir);

        new CsvExporter(config, resultsDir).exportAll(results, company, scenarios);
        final ComparisonGenerator comparison = ComparisonGenerator.from(results);
        comparison.writeCsv(resultsDir.resolve("baseline-vs-optimized.csv"));
        final VmConfigurationComparison vmComparison = VmConfigurationComparison.from(config, results);
        vmComparison.writeCsv(resultsDir.resolve("vm-configuration-comparison.csv"));
        final List<Path> csvFiles = new ArrayList<>(List.of(
                resultsDir.resolve("normal-load.csv"), resultsDir.resolve("high-load.csv"),
                resultsDir.resolve("peak-load.csv"), resultsDir.resolve("performance-comparison.csv"),
                resultsDir.resolve("cost-comparison.csv"), resultsDir.resolve("host-utilization.csv"),
                resultsDir.resolve("vm-placement.csv"), resultsDir.resolve("all-cloudlet-results.csv"),
                resultsDir.resolve("cost-per-vm.csv"), resultsDir.resolve("baseline-vs-optimized.csv"),
                resultsDir.resolve("vm-configuration-comparison.csv")));
        for (Path csv : csvFiles) {
            if (!Files.isRegularFile(csv) || Files.size(csv) < 10) {
                throw new IOException("CSV export did not produce a usable file: " + csv);
            }
        }

        final ChartGenerator chartsGenerator = new ChartGenerator();
        final List<Path> charts = new ArrayList<>(chartsGenerator.generateAll(results, chartsDir));
        charts.addAll(chartsGenerator.generateComparisonCharts(comparison, chartsDir));
        charts.addAll(chartsGenerator.generateVmCharts(vmComparison, chartsDir));
        final List<DiagramOutput> diagrams = new DiagramGenerator().generateAll(config, results, diagramsDir);
        final List<Path> screenshots = copyScreenshots(config, reportsDir);
        final HtmlReportGenerator.ReportBundle html = new HtmlReportGenerator()
                .generate(config, company, results, charts, diagrams, comparison, vmComparison,
                        screenshots, reportsDir);

        Path englishPdf = null;
        Path arabicPdf = null;
        boolean pdfRendered = false;
        String pdfNote;
        final ChromePdfRenderer chrome = new ChromePdfRenderer();
        if (!renderPdf) {
            pdfNote = "PDF rendering disabled by request; HTML reports remain available.";
        } else if (!chrome.isAvailable()) {
            pdfNote = "Chrome/Chromium was not found; PDF files were not rendered. HTML reports remain available.";
        } else {
            englishPdf = reportsDir.resolve("CyberAgent-CloudSimulation-Report-EN.pdf");
            arabicPdf = reportsDir.resolve("CyberAgent-CloudSimulation-Report-AR.pdf");
            try {
                chrome.render(html.englishHtml(), englishPdf);
                chrome.render(html.arabicHtml(), arabicPdf);
                pdfRendered = true;
                pdfNote = "Rendered with " + chrome.executable();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("PDF rendering interrupted", e);
            }
        }

        final List<Path> artifacts = collectArtifacts(resultsDir);
        final PipelineManifest manifest = new PipelineManifest(
                resultsDir, csvFiles, charts, diagrams, screenshots, html.englishHtml(), html.arabicHtml(),
                englishPdf, arabicPdf, pdfRendered, pdfNote, artifacts);
        writeManifest(config, company, results, manifest, resultsDir.resolve("artifact-manifest.json"));
        writeSummary(manifest, resultsDir.resolve("pipeline-summary.txt"));
        return manifest;
    }

    private static List<Path> copyScreenshots(final AppConfig config, final Path reportsDir)
            throws IOException {
        final Path source = config.configDirectory().toAbsolutePath().normalize()
                .getParent().resolve("screenshots");
        if (!Files.isDirectory(source)) {
            return List.of();
        }
        final List<Path> sourceFiles;
        try (var stream = Files.list(source)) {
            sourceFiles = stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".png"))
                    .sorted()
                    .toList();
        }
        if (sourceFiles.isEmpty()) {
            return List.of();
        }
        final Path target = reportsDir.resolve("screenshots");
        Files.createDirectories(target);
        final List<Path> copied = new ArrayList<>();
        for (Path file : sourceFiles) {
            final Path destination = target.resolve(file.getFileName().toString());
            Files.copy(file, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            copied.add(destination);
        }
        return List.copyOf(copied);
    }

    private static List<Path> collectArtifacts(final Path root) throws IOException {
        try (var stream = Files.walk(root)) {
            return stream.filter(Files::isRegularFile)
                    .filter(path -> !path.getFileName().toString().equals("artifact-manifest.json"))
                    .sorted(Comparator.comparing(path -> root.relativize(path).toString()))
                    .toList();
        }
    }

    private static void writeManifest(
            final AppConfig config,
            final Company company,
            final List<ExperimentResult> results,
            final PipelineManifest manifest,
            final Path manifestPath) throws IOException {
        final StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"generatedAt\": \"").append(json(Instant.now().toString())).append("\",\n");
        json.append("  \"company\": \"").append(json(company.name())).append("\",\n");
        json.append("  \"employees\": ").append(company.totalEmployees()).append(",\n");
        json.append("  \"departments\": ").append(company.departmentCount()).append(",\n");
        json.append("  \"experiments\": ").append(results.size()).append(",\n");
        json.append("  \"cloudletRows\": ").append(results.stream().mapToInt(r -> r.metrics().totalCloudlets()).sum()).append(",\n");
        json.append("  \"completedCloudlets\": ").append(results.stream().mapToInt(r -> r.metrics().completedCloudlets()).sum()).append(",\n");
        json.append("  \"failedCloudlets\": ").append(results.stream().mapToInt(r -> r.metrics().failedCloudlets()).sum()).append(",\n");
        json.append("  \"charts\": ").append(manifest.charts().size()).append(",\n");
        json.append("  \"diagrams\": ").append(manifest.diagrams().size()).append(",\n");
        json.append("  \"screenshots\": ").append(manifest.screenshots().size()).append(",\n");
        json.append("  \"pdfRendered\": ").append(manifest.pdfRendered()).append(",\n");
        json.append("  \"pdfNote\": \"").append(json(manifest.pdfNote())).append("\",\n");
        json.append("  \"seed\": ").append(config.seed()).append(",\n");
        json.append("  \"artifacts\": [\n");
        for (int i = 0; i < manifest.artifacts().size(); i++) {
            final Path artifact = manifest.artifacts().get(i);
            final String relative = manifest.resultsDir().relativize(artifact).toString().replace('\\', '/');
            json.append("    {\"path\": \"").append(json(relative))
                    .append("\", \"bytes\": ").append(Files.size(artifact))
                    .append(", \"sha256\": \"").append(sha256(artifact))
                    .append("\", \"mediaType\": \"").append(json(mediaType(artifact))).append("\"}");
            json.append(i == manifest.artifacts().size() - 1 ? "\n" : ",\n");
        }
        json.append("  ]\n}\n");
        Files.writeString(manifestPath, json.toString(), StandardCharsets.UTF_8);
    }

    private static void writeSummary(final PipelineManifest manifest, final Path output) throws IOException {
        final String text = """
                CyberAgent CloudSim delivery pipeline
                Generated: %s
                Artifacts: %d
                Charts: %d
                Diagrams: %d
                Screenshots: %d
                English report: %s
                Arabic report: %s
                English PDF: %s
                Arabic PDF: %s
                PDF note: %s

                Every performance and cost value in these artifacts came from a measured
                CloudSim Plus 8.0.0 experiment. The artifact manifest records SHA-256 hashes.
                """.formatted(Instant.now(), manifest.artifacts().size(), manifest.charts().size(),
                manifest.diagrams().size(), manifest.screenshots().size(), manifest.englishHtml(), manifest.arabicHtml(),
                manifest.englishPdf() == null ? "not rendered" : manifest.englishPdf(),
                manifest.arabicPdf() == null ? "not rendered" : manifest.arabicPdf(),
                manifest.pdfNote());
        Files.writeString(output, text, StandardCharsets.UTF_8);
    }

    private static String sha256(final Path path) throws IOException {
        try {
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var stream = Files.newInputStream(path)) {
                final byte[] buffer = new byte[8192];
                int read;
                while ((read = stream.read(buffer)) >= 0) {
                    digest.update(buffer, 0, read);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static String mediaType(final Path path) {
        final String name = path.getFileName().toString().toLowerCase();
        if (name.endsWith(".csv")) {
            return "text/csv";
        }
        if (name.endsWith(".html")) {
            return "text/html";
        }
        if (name.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (name.endsWith(".png")) {
            return "image/png";
        }
        if (name.endsWith(".svg")) {
            return "image/svg+xml";
        }
        if (name.endsWith(".drawio")) {
            return "application/vnd.jgraph.mxfile";
        }
        if (name.endsWith(".json")) {
            return "application/json";
        }
        return "text/plain";
    }

    private static String json(final String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
}
