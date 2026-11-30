package com.cyberagent.cloudsim.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Small, dependency-free CSV helper used for configuration and result export. */
public final class CsvUtils {
    private CsvUtils() {
    }

    public static List<String> parseLine(final String line) {
        final List<String> values = new ArrayList<>();
        final StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            final char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == ',' && !quoted) {
                values.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        values.add(current.toString().trim());
        return values;
    }

    public static List<List<String>> read(final Path path) throws IOException {
        final List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        final List<List<String>> rows = new ArrayList<>();
        for (String line : lines) {
            if (line.isBlank() || line.trim().startsWith("#")) {
                continue;
            }
            rows.add(parseLine(line));
        }
        return rows;
    }

    public static String escape(final Object value) {
        if (value == null) {
            return "";
        }
        final String text = value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    public static void writeRows(final Path path, final List<String> headers, final List<List<?>> rows) throws IOException {
        Files.createDirectories(path.getParent());
        final StringBuilder out = new StringBuilder();
        out.append(String.join(",", headers)).append('\n');
        for (List<?> row : rows) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) {
                    out.append(',');
                }
                out.append(escape(row.get(i)));
            }
            out.append('\n');
        }
        Files.writeString(path, out.toString(), StandardCharsets.UTF_8);
    }
}
