package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.TestFixtures;
import com.cyberagent.cloudsim.company.Company;
import com.cyberagent.cloudsim.company.CompanyFactory;
import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlReportGeneratorTest {
    @TempDir
    Path tempDir;

    @Test
    void writesEnglishAndArabicReportsFromMeasuredResults() throws Exception {
        final AppConfig config = ConfigLoader.loadDefault();
        final Company company = CompanyFactory.create(config);
        final var results = TestFixtures.sampleResults();
        final List<Path> charts = new ChartGenerator().generateAll(results, tempDir.resolve("charts"));
        final var diagrams = new DiagramGenerator().generateAll(config, results, tempDir.resolve("diagrams"));

        final HtmlReportGenerator.ReportBundle bundle = new HtmlReportGenerator()
                .generate(config, company, results, charts, diagrams, tempDir.resolve("reports"));

        assertTrue(Files.isRegularFile(bundle.englishHtml()));
        assertTrue(Files.isRegularFile(bundle.arabicHtml()));
        assertTrue(Files.size(bundle.englishHtml()) > 20_000);
        assertTrue(Files.size(bundle.arabicHtml()) > 20_000);

        final String english = Files.readString(bundle.englishHtml());
        final String arabic = Files.readString(bundle.arabicHtml());
        assertTrue(english.contains("CyberAgent Technologies"));
        assertTrue(english.contains("Engineering the Digital Future."));
        assertTrue(english.contains("illustrative"));
        assertTrue(english.contains("54,000"));
        assertTrue(english.contains("../charts/makespan-by-policy.png"));
        assertTrue(english.contains("../diagrams/network-topology.png"));
        assertTrue(english.contains("EXP-PEAK-WF-SS"));
        assertTrue(english.contains("Baseline vs optimized"));
        assertTrue(english.contains("VM configuration comparison"));
        assertTrue(english.contains("15. Conclusion"));
        assertTrue(english.contains("Cloud-native software product"));

        assertTrue(arabic.contains("dir=\"rtl\""));
        assertTrue(arabic.contains("lang=\"ar\""));
        assertTrue(arabic.contains("تقرير محاكاة"));
        assertTrue(arabic.contains("../charts/"));
        assertTrue(arabic.contains("EXP-PEAK-WF-SS"));
        assertTrue(arabic.contains("Noto Naskh Arabic"));
        assertTrue(arabic.contains("المقارنة بين الأساس والمحسّن"));
        assertTrue(arabic.contains("مقارنة إعدادات الأجهزة الافتراضية"));
        assertTrue(arabic.contains("15. الخلاصة"));

        assertTrue(count(english, "EXP-") >= 18);
        assertFalse(english.contains("NaN"));
        assertFalse(english.contains("Infinity"));
        assertFalse(arabic.contains("NaN"));
        assertFalse(arabic.contains("Infinity"));
    }

    private static int count(final String text, final String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }
}
