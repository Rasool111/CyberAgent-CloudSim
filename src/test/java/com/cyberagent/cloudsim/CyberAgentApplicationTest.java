package com.cyberagent.cloudsim;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CyberAgentApplicationTest {
    @Test
    void parsesExplicitConfigurationAndOutputPaths() {
        final CyberAgentApplication.Options options = CyberAgentApplication.parseOptions(new String[]{
                "--config", "config", "--results", "build/results", "--no-pdf"
        });

        assertEquals(Path.of("config"), options.configDir());
        assertEquals(Path.of("build/results"), options.resultsDir());
        assertFalse(options.renderPdf());
        assertFalse(options.help());
    }

    @Test
    void defaultsToResultsAndPdfRendering() {
        final CyberAgentApplication.Options options = CyberAgentApplication.parseOptions(new String[]{});
        assertEquals(Path.of("results"), options.resultsDir());
        assertTrue(options.renderPdf());
        assertFalse(options.help());
    }

    @Test
    void rejectsUnknownOptionsAndMissingValues() {
        assertThrows(IllegalArgumentException.class,
                () -> CyberAgentApplication.parseOptions(new String[]{"--unknown"}));
        assertThrows(IllegalArgumentException.class,
                () -> CyberAgentApplication.parseOptions(new String[]{"--config"}));
        assertThrows(IllegalArgumentException.class,
                () -> CyberAgentApplication.parseOptions(new String[]{"--results"}));
    }
}
