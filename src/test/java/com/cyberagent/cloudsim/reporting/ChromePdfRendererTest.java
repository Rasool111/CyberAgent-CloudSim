package com.cyberagent.cloudsim.reporting;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ChromePdfRendererTest {
    @TempDir
    Path tempDir;

    @Test
    void rendersArabicAndLatinHtmlToPdf() throws Exception {
        final ChromePdfRenderer renderer = new ChromePdfRenderer();
        assumeTrue(renderer.isAvailable(), "Chrome/Chromium is not installed on this machine");
        final Path html = tempDir.resolve("sample.html");
        Files.writeString(html, """
                <!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="UTF-8">
                <style>body{font-family:'Noto Naskh Arabic',sans-serif;font-size:20pt}</style></head>
                <body><h1>تقرير محاكاة السحابة</h1><p>CyberAgent Technologies 50 employees</p></body></html>
                """, StandardCharsets.UTF_8);
        final Path pdf = tempDir.resolve("sample.pdf");

        final Path output = renderer.render(html, pdf);

        assertEquals(pdf, output);
        assertTrue(Files.isRegularFile(pdf));
        assertTrue(Files.size(pdf) > 1_000);
        final byte[] header = new byte[5];
        try (var stream = Files.newInputStream(pdf)) {
            assertEquals(5, stream.read(header));
        }
        assertEquals("%PDF-", new String(header, StandardCharsets.US_ASCII));
    }
}
