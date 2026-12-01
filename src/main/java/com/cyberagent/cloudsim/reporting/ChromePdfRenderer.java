package com.cyberagent.cloudsim.reporting;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Converts the generated HTML reports to PDF with headless Chrome/Chromium.
 * Chrome is used because it provides correct Arabic shaping and embeds the
 * installed Noto Arabic fonts without an extra PDF library.
 */
public final class ChromePdfRenderer {
    private final String executable;

    public ChromePdfRenderer() {
        this(System.getProperty("cyberagent.chrome", System.getenv().getOrDefault("CHROME_BIN", "")));
    }

    public ChromePdfRenderer(final String executable) {
        this.executable = executable == null || executable.isBlank() ? findChrome() : executable;
    }

    public boolean isAvailable() {
        return executable != null && !executable.isBlank() && Files.isExecutable(Path.of(executable));
    }

    public String executable() {
        return executable;
    }

    public Path render(final Path html, final Path pdf) throws IOException, InterruptedException {
        if (!isAvailable()) {
            throw new IllegalStateException("Chrome/Chromium is not available; cannot render " + pdf);
        }
        if (!Files.isRegularFile(html)) {
            throw new IllegalArgumentException("HTML report does not exist: " + html);
        }
        Files.createDirectories(pdf.toAbsolutePath().getParent());
        Files.deleteIfExists(pdf);
        final Path profile = Files.createTempDirectory("cyberagent-chrome-");
        final Path log = Files.createTempFile("cyberagent-chrome-", ".log");
        final List<String> command = new ArrayList<>();
        command.add(executable);
        command.add("--headless=new");
        command.add("--disable-gpu");
        command.add("--no-sandbox");
        command.add("--disable-dev-shm-usage");
        command.add("--allow-file-access-from-files");
        command.add("--no-pdf-header-footer");
        command.add("--virtual-time-budget=5000");
        command.add("--user-data-dir=" + profile);
        command.add("--print-to-pdf=" + pdf.toAbsolutePath());
        command.add(html.toAbsolutePath().toUri().toString());

        final Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        if (!process.waitFor(180, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("Chrome PDF rendering timed out for " + html);
        }
        final int exit = process.exitValue();
        if (exit != 0 || !Files.isRegularFile(pdf) || Files.size(pdf) < 100) {
            final String output = Files.readString(log);
            throw new IOException("Chrome PDF rendering failed (exit " + exit + "): "
                    + output.substring(0, Math.min(4000, output.length())));
        }
        try (var stream = Files.newInputStream(pdf)) {
            final byte[] header = new byte[5];
            if (stream.read(header) != 5 || !new String(header).equals("%PDF-")) {
                throw new IOException("Chrome did not produce a valid PDF: " + pdf);
            }
        }
        return pdf;
    }

    private static String findChrome() {
        for (String candidate : List.of(
                "/usr/bin/google-chrome",
                "/usr/bin/google-chrome-stable",
                "/usr/bin/chromium",
                "/usr/bin/chromium-browser",
                "/snap/bin/chromium")) {
            if (Files.isExecutable(Path.of(candidate))) {
                return candidate;
            }
        }
        return "";
    }
}
