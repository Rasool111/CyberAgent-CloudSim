package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.TestFixtures;
import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiagramGeneratorTest {
    @TempDir
    Path tempDir;

    @Test
    void writesEveryEditableDiagramWithSvgAndPngPreviews() throws Exception {
        final AppConfig config = ConfigLoader.loadDefault();
        final List<DiagramGenerator.DiagramOutput> diagrams =
                new DiagramGenerator().generateAll(config, TestFixtures.sampleResults(), tempDir);

        assertEquals(9, diagrams.size());
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        for (DiagramGenerator.DiagramOutput output : diagrams) {
            assertTrue(Files.isRegularFile(output.drawio()), () -> "Missing drawio: " + output.drawio());
            assertTrue(Files.isRegularFile(output.svg()), () -> "Missing SVG: " + output.svg());
            assertTrue(Files.isRegularFile(output.png()), () -> "Missing PNG: " + output.png());
            assertTrue(Files.readString(output.drawio()).contains("<mxfile"), "not a draw.io file: " + output.drawio());
            factory.newDocumentBuilder().parse(output.drawio().toFile());
            assertTrue(Files.readString(output.svg()).contains("<svg"), "not an SVG: " + output.svg());
            assertTrue(Files.size(output.png()) > 5_000, "PNG too small: " + output.png());
            final BufferedImage image = ImageIO.read(output.png().toFile());
            assertTrue(image != null && image.getWidth() >= 800, "invalid PNG: " + output.png());
        }

        final DiagramGenerator.DiagramOutput network = diagrams.stream()
                .filter(d -> d.name().equals("network-topology")).findFirst().orElseThrow();
        final String networkDrawio = Files.readString(network.drawio());
        for (String node : List.of("R1", "FW1", "SW-Core", "SW-DMZ", "SW-LAN", "LB1",
                "WEB1", "WEB2", "API1", "API2", "DB1", "DB2", "ST1", "MON1", "Internet")) {
            assertTrue(networkDrawio.contains("value=\"" + node), () -> "network diagram misses " + node);
        }

        final DiagramGenerator.DiagramOutput placement = diagrams.stream()
                .filter(d -> d.name().equals("vm-placement")).findFirst().orElseThrow();
        final String placementDrawio = Files.readString(placement.drawio());
        assertTrue(placementDrawio.contains("Web Server 1"));
        assertTrue(placementDrawio.contains("QA Automation"));

        final DiagramGenerator.DiagramOutput dataPlane = diagrams.stream()
                .filter(d -> d.name().equals("network-two-plane")).findFirst().orElseThrow();
        final String dataPlaneDrawio = Files.readString(dataPlane.drawio());
        assertTrue(dataPlaneDrawio.contains("BRITE"));
        assertTrue(dataPlaneDrawio.contains("NetworkCloudlets"));

        assertTrue(diagrams.stream().anyMatch(d -> d.name().equals("baseline-vs-optimized")));
        assertTrue(diagrams.stream().anyMatch(d -> d.name().equals("vm-configuration-comparison")));
    }
}
