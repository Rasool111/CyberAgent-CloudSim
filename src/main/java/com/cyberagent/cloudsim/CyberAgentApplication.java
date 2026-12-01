package com.cyberagent.cloudsim;

import com.cyberagent.cloudsim.company.Company;
import com.cyberagent.cloudsim.company.CompanyFactory;
import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.reporting.ArtifactPipeline;
import com.cyberagent.cloudsim.simulation.ExperimentRunner;
import com.cyberagent.cloudsim.workloads.WorkloadScenarios;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;

/** Command-line entry point for the complete CyberAgent evidence pipeline. */
public final class CyberAgentApplication {
    private static final Logger LOGGER = LoggerFactory.getLogger(CyberAgentApplication.class);

    public record Options(Path configDir, Path resultsDir, boolean renderPdf, boolean help) {
    }

    private CyberAgentApplication() {
    }

    public static void main(final String[] args) {
        try {
            final Options options = parseOptions(args);
            if (options.help()) {
                System.out.println(usage());
                return;
            }
            final AppConfig config = options.configDir() == null
                    ? ConfigLoader.loadDefault()
                    : ConfigLoader.load(options.configDir());
            final Path resultsDir = options.resultsDir().toAbsolutePath().normalize();
            final Company company = CompanyFactory.create(config);
            LOGGER.info("CyberAgent Technologies: {} employees, {} departments, seed {}",
                    company.totalEmployees(), company.departmentCount(), config.seed());
            LOGGER.info("Results directory: {}", resultsDir);

            final WorkloadScenarios workloadScenarios = new WorkloadScenarios(config);
            final List<ExperimentResult> results = new ExperimentRunner(config).runAll();
            final ArtifactPipeline.PipelineManifest manifest = new ArtifactPipeline().generate(
                    config, company, results, workloadScenarios.all(), resultsDir, options.renderPdf());

            LOGGER.info("Delivery pipeline complete: {} CSVs, {} charts, {} diagrams, PDF={}",
                    manifest.csvFiles().size(), manifest.charts().size(), manifest.diagrams().size(),
                    manifest.pdfRendered());
            System.out.println();
            System.out.println("CyberAgent CloudSim complete");
            System.out.println("  Results:  " + manifest.resultsDir());
            System.out.println("  CSV:      " + manifest.csvFiles().size());
            System.out.println("  Charts:   " + manifest.charts().size());
            System.out.println("  Diagrams: " + manifest.diagrams().size());
            System.out.println("  English:  " + manifest.englishHtml());
            System.out.println("  Arabic:   " + manifest.arabicHtml());
            System.out.println("  PDF:      " + (manifest.pdfRendered() ? "rendered" : manifest.pdfNote()));
            System.out.println("  Manifest: " + resultsDir.resolve("artifact-manifest.json"));
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println();
            System.err.println(usage());
            System.exit(2);
        } catch (Exception e) {
            LOGGER.error("CyberAgent pipeline failed", e);
            System.exit(1);
        }
    }

    public static Options parseOptions(final String[] args) {
        Path configDir = null;
        Path resultsDir = Path.of("results");
        boolean renderPdf = true;
        boolean help = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--config" -> {
                    final String value = valueAfter(args, i, "--config");
                    configDir = Path.of(value);
                    i++;
                }
                case "--results" -> {
                    final String value = valueAfter(args, i, "--results");
                    resultsDir = Path.of(value);
                    i++;
                }
                case "--no-pdf" -> renderPdf = false;
                case "--pdf" -> renderPdf = true;
                case "--help", "-h" -> help = true;
                default -> throw new IllegalArgumentException("Unknown option: " + args[i]);
            }
        }
        return new Options(configDir, resultsDir, renderPdf, help);
    }

    private static String valueAfter(final String[] args, final int index, final String option) {
        if (index + 1 >= args.length || args[index + 1].startsWith("--")) {
            throw new IllegalArgumentException("Option " + option + " requires a value");
        }
        return args[index + 1];
    }

    private static String usage() {
        return """
                Usage: java -jar cyberagent-cloudsim-1.0.0.jar [options]
                  --config <dir>   configuration directory (default: config)
                  --results <dir>  output directory (default: results)
                  --no-pdf         generate HTML reports but skip Chrome PDF rendering
                  --pdf            render English and Arabic PDFs (default)
                  --help, -h       show this help
                """;
    }
}
