package com.cyberagent.cloudsim.reporting;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.DepartmentConfig;
import com.cyberagent.cloudsim.config.VmConfig;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.metrics.VmPlacement;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Generates editable Draw.io source and independent SVG/PNG previews for the
 * six required project diagrams. Preview images are rendered from the same
 * in-memory node/edge model, so they cannot drift from the editable source.
 */
public final class DiagramGenerator {
    private static final int CANVAS_WIDTH = 1600;
    private static final int TITLE_HEIGHT = 90;

    public record DiagramOutput(String name, String title, Path drawio, Path svg, Path png) {
    }

    public List<DiagramOutput> generateAll(
            final AppConfig config,
            final List<ExperimentResult> results,
            final Path outputDir) throws IOException {
        if (results == null || results.isEmpty()) {
            throw new IllegalArgumentException("VM placement diagrams require measured experiment results");
        }
        Files.createDirectories(outputDir);
        final List<DiagramOutput> outputs = new ArrayList<>();
        outputs.add(write(companyDiagram(config), outputDir));
        outputs.add(write(networkDiagram(config), outputDir));
        outputs.add(write(networkDataPlaneDiagram(config), outputDir));
        outputs.add(write(datacenterDiagram(config), outputDir));
        outputs.add(write(placementDiagram(config, results), outputDir));
        outputs.add(write(schedulingDiagram(), outputDir));
        outputs.add(write(methodologyDiagram(), outputDir));
        outputs.add(write(baselineOptimizedDiagram(results), outputDir));
        outputs.add(write(vmComparisonDiagram(config, results), outputDir));
        return List.copyOf(outputs);
    }

    private Diagram companyDiagram(final AppConfig config) {
        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();
        final int width = CANVAS_WIDTH;
        final int height = 900;
        nodes.add(new Node("company", "CyberAgent Technologies\n%d employees | %d departments"
                .formatted(config.totalEmployees(), config.departmentCount()),
                620, 100, 360, 78, "#1F4E79", "#0B2E4F"));
        nodes.add(new Node("D01", "D01 Executive Management\n1 employee (governance office)",
                620, 230, 360, 70, "#C55A11", "#843A0B"));
        edges.add(new Edge("company", "D01", "Executive reporting"));

        final List<DepartmentConfig> departments = config.departments();
        for (int i = 0; i < departments.size(); i++) {
            final DepartmentConfig department = departments.get(i);
            final int col = i % 4;
            final int row = i / 4;
            final int x = 70 + col * 380;
            final int y = 390 + row * 190;
            nodes.add(new Node(department.id(),
                    "%s %s\n%d employees".formatted(department.id(), department.name(), department.employeeCount()),
                    x, y, 330, 92, "#2E75B6", "#174A73"));
            edges.add(new Edge("D01", department.id(), "Leads"));
        }
        nodes.add(new Node("total", "Headcount control total: %d employees\n%d delivery departments + 1 executive office"
                .formatted(config.totalEmployees(), config.departmentCount()),
                470, 790, 660, 66, "#E2F0D9", "#548235"));
        return new Diagram("company-organization", "CyberAgent Technologies Organisation",
                width, height, nodes, edges);
    }

    private Diagram networkDiagram(final AppConfig config) {
        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();
        nodes.add(new Node("Internet", "Internet\nExternal endpoint (not one of the 14 logical nodes)",
                610, 100, 380, 66, "#F2F2F2", "#7F7F7F"));
        nodes.add(new Node("R1", "R1\nEdge Router", 700, 205, 200, 64, "#9DC3E6", "#1F4E79"));
        nodes.add(new Node("FW1", "FW1\nPerimeter Firewall", 700, 300, 200, 64, "#F4B183", "#843A0B"));
        nodes.add(new Node("SW-Core", "SW-Core\nCore Switch", 700, 395, 200, 64, "#A9D18E", "#375623"));
        nodes.add(new Node("SW-DMZ", "SW-DMZ\nDMZ Switch", 440, 500, 200, 64, "#A9D18E", "#375623"));
        nodes.add(new Node("SW-LAN", "SW-LAN\nInternal LAN Switch", 960, 500, 220, 64, "#A9D18E", "#375623"));
        nodes.add(new Node("LB1", "LB1\nLoad Balancer", 440, 610, 200, 64, "#FFD966", "#7F6000"));
        nodes.add(new Node("WEB1", "WEB1\nWeb Server 1", 230, 720, 210, 64, "#9DC3E6", "#1F4E79"));
        nodes.add(new Node("WEB2", "WEB2\nWeb Server 2", 500, 720, 210, 64, "#9DC3E6", "#1F4E79"));
        nodes.add(new Node("API1", "API1\nAPI Server 1", 770, 720, 210, 64, "#9DC3E6", "#1F4E79"));
        nodes.add(new Node("API2", "API2\nAPI Server 2", 1040, 720, 210, 64, "#9DC3E6", "#1F4E79"));
        nodes.add(new Node("DB1", "DB1\nPrimary Database", 230, 825, 210, 64, "#D9E2F3", "#2F5597"));
        nodes.add(new Node("DB2", "DB2\nDatabase Replica", 500, 825, 210, 64, "#D9E2F3", "#2F5597"));
        nodes.add(new Node("ST1", "ST1\nStorage Server", 770, 825, 210, 64, "#D9E2F3", "#2F5597"));
        nodes.add(new Node("MON1", "MON1\nMonitoring and CI", 1040, 825, 210, 64, "#D9E2F3", "#2F5597"));

        for (var link : config.networkLinks()) {
            edges.add(new Edge(link.source(), link.target(),
                    link.bandwidthMbps() + " Mbps / " + trim(link.delayMs()) + " ms"));
        }
        return new Diagram("network-topology", "CyberAgent 14-Node Logical Network Topology",
                CANVAS_WIDTH, 1000, nodes, edges);
    }

    private Diagram networkDataPlaneDiagram(final AppConfig config) {
        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();
        nodes.add(new Node("control", "Control plane · CloudSim Plus BRITE\n%d logical nodes | %d configured links"
                .formatted(config.networkNodes().size(), config.networkLinks().size()),
                60, 130, 520, 100, "#1F4E79", "#0B2E4F"));
        nodes.add(new Node("internet", "Internet external endpoint\nBroker attachment from Internet → R1", 120, 300, 400, 90,
                "#9DC3E6", "#1F4E79"));
        nodes.add(new Node("dc-control", "Datacenter attachment\nFW1 → SW-Core configured link", 120, 450, 400, 90,
                "#9DC3E6", "#1F4E79"));
        nodes.add(new Node("topology", "Real SimEntity endpoints\nR1 · FW1 · SW-Core · SW-DMZ · SW-LAN · LB1\nWEB1/2 · API1/2 · DB1/2 · ST1 · MON1",
                60, 610, 520, 130, "#D9E2F3", "#2F5597"));
        nodes.add(new Node("fabric", "Data plane · CloudSim Plus switch fabric\nroot / aggregate / edge switches\nbandwidth + switching delay derived from config",
                960, 130, 560, 130, "#375623", "#1E3A12"));
        nodes.add(new Node("pair", "Paired NetworkCloudlets\nclient: send request + execute\nserver: execute + send response\nnon-blocking; no receive wait",
                960, 330, 560, 150, "#2E75B6", "#174A73"));
        nodes.add(new Node("vm", "Measured VM pair\nsource VM → destination VM\npacket bytes from configured input/output MB", 960, 540, 560, 100,
                "#A9D18E", "#375623"));
        nodes.add(new Node("timing", "Measured timing evidence\npacket transfer and waiting feeds\nmakespan · P95 waiting · cost",
                960, 700, 560, 100, "#E2F0D9", "#548235"));
        edges.add(new Edge("control", "internet", "broker path"));
        edges.add(new Edge("control", "dc-control", "datacenter path"));
        edges.add(new Edge("control", "topology", "maps 14 nodes"));
        edges.add(new Edge("fabric", "pair", "switches packets"));
        edges.add(new Edge("pair", "vm", "executes on VMs"));
        edges.add(new Edge("vm", "timing", "measured events"));
        edges.add(new Edge("topology", "fabric", "two-plane separation"));
        return new Diagram("network-two-plane", "Two-Plane Network: BRITE Control Plane and CloudSim Switch Data Plane",
                CANVAS_WIDTH, 900, nodes, edges);
    }

    private Diagram baselineOptimizedDiagram(final List<ExperimentResult> results) {
        final ComparisonGenerator comparison = ComparisonGenerator.from(results);
        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();
        nodes.add(new Node("objective", "Selection objective\n" + ComparisonGenerator.OBJECTIVE, 420, 100, 760, 80,
                "#FFD966", "#7F6000"));
        int index = 0;
        for (ComparisonGenerator.ScenarioComparison row : comparison.comparisons()) {
            final int y = 260 + index * 210;
            final String scenario = switch (row.scenarioId()) {
                case "normal" -> "Normal load";
                case "high" -> "High load";
                default -> "Peak load";
            };
            final String baselineId = "baseline-" + row.scenarioId();
            final String optimizedId = "optimized-" + row.scenarioId();
            final String deltaId = "delta-" + row.scenarioId();
            nodes.add(new Node(baselineId, "Baseline · FirstFit + TimeShared\n" + row.baselineExperimentId()
                    + "\nmakespan " + fmt(row.baselineMakespanSeconds()) + " s",
                    80, y, 420, 120, "#9DC3E6", "#1F4E79"));
            nodes.add(new Node(optimizedId, "Optimized · " + scenario + "\n" + row.optimizedExperimentId()
                    + "\nmakespan " + fmt(row.optimizedMakespanSeconds()) + " s",
                    580, y, 420, 120, "#A9D18E", "#375623"));
            nodes.add(new Node(deltaId, "Measured delta\nmakespan " + signed(row.makespanImprovementPercent())
                    + "%\ncost " + signed(row.costImprovementPercent()) + "%",
                    1080, y, 420, 120, "#E2F0D9", "#548235"));
            edges.add(new Edge(baselineId, optimizedId, "objective"));
            edges.add(new Edge(optimizedId, deltaId, "measured"));
            edges.add(new Edge("objective", baselineId, "scenario " + scenario));
            index++;
        }
        return new Diagram("baseline-vs-optimized", "Baseline vs Optimized Configuration by Scenario",
                CANVAS_WIDTH, 980, nodes, edges);
    }

    private Diagram vmComparisonDiagram(
            final AppConfig config,
            final List<ExperimentResult> results) {
        final VmConfigurationComparison comparison = VmConfigurationComparison.from(config, results);
        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();
        nodes.add(new Node("summary", "Measured 12-VM comparison\ncheapest reservation: VM "
                + comparison.cheapestReservation().vmId() + " · $"
                + fmt(comparison.cheapestReservation().reservationCostPerHourUsd())
                + "/hour\nbest measured value: VM " + comparison.bestMeasuredValue().vmId()
                + " · $" + fmt(comparison.bestMeasuredValue().averageMeasuredCostPerCloudletUsd())
                + "/cloudlet", 350, 100, 900, 100, "#1F4E79", "#0B2E4F"));
        int index = 0;
        for (VmConfigurationComparison.VmComparisonRow row : comparison.rows()) {
            final int col = index % 4;
            final int rowIndex = index / 4;
            final String id = "vm-" + row.vmId();
            nodes.add(new Node(id, "VM " + row.vmId() + " · " + row.name()
                    + "\n" + row.vCpus() + " vCPU | " + row.ramMb() / 1024 + " GB"
                    + "\nreservation #" + row.reservationCostRank()
                    + " · value #" + row.measuredValueRank(),
                    80 + col * 380, 300 + rowIndex * 190, 330, 130,
                    row.cheapestReservation() ? "#A9D18E" : "#DEEBF7",
                    row.cheapestReservation() ? "#375623" : "#2E75B6"));
            edges.add(new Edge("summary", id, "ranked from measured run"));
            index++;
        }
        return new Diagram("vm-configuration-comparison", "VM Configuration Cost and Value Ranking",
                CANVAS_WIDTH, 1000, nodes, edges);
    }

    private static String signed(final double value) {
        return String.format(Locale.US, "%+.2f", value);
    }

    private Diagram datacenterDiagram(final AppConfig config) {
        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();
        final int width = CANVAS_WIDTH;
        final int height = 900;
        nodes.add(new Node("internet", "Internet / Users\nWorkload source", 650, 100, 300, 66,
                "#F2F2F2", "#7F7F7F"));
        nodes.add(new Node("broker", "Datacenter Broker\nBinds cloudlets to VMs", 620, 210, 360, 70,
                "#FFD966", "#7F6000"));
        nodes.add(new Node("dc", "CyberAgent Datacenter\n4 physical hosts | %d vCPU pool | %d GB VM RAM"
                .formatted(config.totalVCpus(), config.totalVmRamMb() / 1024),
                540, 320, 520, 76, "#1F4E79", "#0B2E4F"));
        edges.add(new Edge("internet", "broker", "submitted workload"));
        edges.add(new Edge("broker", "dc", "placement + scheduling"));

        for (int host = 0; host < config.host().count(); host++) {
            final int x = 60 + host * 390;
            final String label = "Host %d\n%d PEs @ %,d MIPS\n%d GB RAM | %d TB storage\n%d Gbps network"
                    .formatted(host + 1, config.host().pes(), config.host().mipsPerPe(),
                            config.host().ramMb() / 1024, config.host().storageMb() / 1024 / 1024,
                            config.host().bwMbps() / 1000);
            nodes.add(new Node("host-" + host, label, x, 480, 340, 120, "#A9D18E", "#375623"));
            edges.add(new Edge("dc", "host-" + host, "VM allocation"));
        }
        final long vmStorageGb = config.totalVmStorageMb() / 1024;
        nodes.add(new Node("vms", "%d VMs | %d vCPUs | %d GB RAM | %d GB virtual storage\nFirstFit / BestFit / WorstFit placement"
                .formatted(config.vms().size(), config.totalVCpus(), config.totalVmRamMb() / 1024, vmStorageGb),
                380, 690, 840, 82, "#D9E2F3", "#2F5597"));
        edges.add(new Edge("host-0", "vms", "TimeShared / SpaceShared"));
        return new Diagram("datacenter-architecture", "Datacenter, Host and Virtual Resource Architecture",
                width, height, nodes, edges);
    }

    private Diagram placementDiagram(final AppConfig config, final List<ExperimentResult> results) {
        final ExperimentResult baseline = results.stream()
                .filter(r -> r.metrics().experimentId().equals("EXP-NORMAL-FF-TS"))
                .findFirst()
                .orElse(results.get(0));
        final Map<Long, List<VmPlacement>> byHost = new LinkedHashMap<>();
        baseline.vmPlacements().stream()
                .sorted(Comparator.comparingLong(VmPlacement::hostId).thenComparingInt(VmPlacement::vmId))
                .forEach(p -> byHost.computeIfAbsent(p.hostId(), ignored -> new ArrayList<>()).add(p));

        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();
        final int height = 1000;
        nodes.add(new Node("dc", "Measured VM placement: %s\n%s + %s"
                .formatted(baseline.metrics().experimentId(),
                        baseline.metrics().allocationPolicy(), baseline.metrics().schedulingPolicy()),
                480, 100, 640, 70, "#1F4E79", "#0B2E4F"));
        for (int host = 0; host < config.host().count(); host++) {
            final long hostId = host;
            final int x = 40 + host * 390;
            nodes.add(new Node("host-" + host,
                    "Host %d\n%d PEs | %d GB RAM".formatted(host + 1, config.host().pes(),
                            config.host().ramMb() / 1024),
                    x, 220, 340, 72, "#A9D18E", "#375623"));
            edges.add(new Edge("dc", "host-" + host, ""));
            final List<VmPlacement> vms = byHost.getOrDefault(hostId, List.of());
            for (int i = 0; i < vms.size(); i++) {
                final VmPlacement vm = vms.get(i);
                final String label = "VM %d %s\n%s | %d vCPU | %d GB".formatted(
                        vm.vmId(), vm.vmName(), vm.vmRole(), vm.pes(), vm.ramMb() / 1024);
                nodes.add(new Node("vm-" + vm.vmId(), label, x + 20, 320 + i * 100, 300, 74,
                        "#DEEBF7", "#2E75B6"));
                edges.add(new Edge("host-" + host, "vm-" + vm.vmId(), ""));
            }
        }
        return new Diagram("vm-placement", "Measured VM-to-Host Placement", CANVAS_WIDTH, height, nodes, edges);
    }

    private Diagram schedulingDiagram() {
        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();
        nodes.add(new Node("requests", "Department workload requests\n50 / 150 / 250 active users", 80, 160, 300, 80,
                "#DEEBF7", "#2E75B6"));
        nodes.add(new Node("generator", "Deterministic cloudlet generator\n1,000 / 3,000 / 5,000 requests", 440, 160, 320, 80,
                "#DEEBF7", "#2E75B6"));
        nodes.add(new Node("broker", "DatacenterBroker\nSubmit VMs and cloudlets", 820, 160, 300, 80,
                "#FFD966", "#7F6000"));
        nodes.add(new Node("allocate", "VM allocation policy\nFirstFit | BestFit | WorstFit", 1180, 150, 330, 100,
                "#F4B183", "#843A0B"));
        nodes.add(new Node("host", "Suitable host selected\nPE + RAM + bandwidth + storage", 1180, 330, 330, 100,
                "#A9D18E", "#375623"));
        nodes.add(new Node("scheduler", "Cloudlet scheduler\nTimeShared | SpaceShared", 760, 340, 340, 100,
                "#A9D18E", "#375623"));
        nodes.add(new Node("metrics", "Metrics calculator\nmakespan | waiting | utilization | throughput | success", 330, 500, 430, 100,
                "#D9E2F3", "#2F5597"));
        nodes.add(new Node("cost", "Cost calculator\nCPU | memory | storage | bandwidth | platform", 810, 500, 430, 100,
                "#D9E2F3", "#2F5597"));
        nodes.add(new Node("reports", "Exports and reports\nCSV | charts | Draw.io | English + Arabic PDF", 430, 690, 760, 100,
                "#E2F0D9", "#548235"));
        edges.add(new Edge("requests", "generator", "generate"));
        edges.add(new Edge("generator", "broker", "bind roles"));
        edges.add(new Edge("broker", "allocate", "place VMs"));
        edges.add(new Edge("allocate", "host", "evaluate"));
        edges.add(new Edge("host", "scheduler", "run cloudlets"));
        edges.add(new Edge("scheduler", "metrics", "measured events"));
        edges.add(new Edge("scheduler", "cost", "measured usage"));
        edges.add(new Edge("metrics", "reports", "results"));
        edges.add(new Edge("cost", "reports", "results"));
        return new Diagram("scheduling-workflow", "Scheduling and Measurement Workflow", CANVAS_WIDTH, 900, nodes, edges);
    }

    private Diagram methodologyDiagram() {
        final List<Node> nodes = new ArrayList<>();
        final List<Edge> edges = new ArrayList<>();
        nodes.add(new Node("scenarios", "3 workload scenarios\nNormal | High | Peak", 80, 170, 350, 100,
                "#DEEBF7", "#2E75B6"));
        nodes.add(new Node("alloc", "3 allocation policies\nFirstFit | BestFit | WorstFit", 520, 90, 380, 100,
                "#F4B183", "#843A0B"));
        nodes.add(new Node("sched", "2 cloudlet schedulers\nTimeShared | SpaceShared", 520, 250, 380, 100,
                "#A9D18E", "#375623"));
        nodes.add(new Node("matrix", "3 x 3 x 2 = 18 experiments\nidentical seeded workload per scenario", 1020, 170, 450, 100,
                "#FFD966", "#7F6000"));
        nodes.add(new Node("metrics", "Measured outputs\nexecution | waiting | CPU | makespan | throughput | success", 120, 440, 630, 110,
                "#D9E2F3", "#2F5597"));
        nodes.add(new Node("cost", "Cost outputs\nCPU | memory | storage | bandwidth | platform | per second", 830, 440, 630, 110,
                "#D9E2F3", "#2F5597"));
        nodes.add(new Node("validate", "Validation gates\n54,000 cloudlet rows | 18 summaries | 14 charts | 9 diagrams", 300, 650, 1000, 100,
                "#E2F0D9", "#548235"));
        nodes.add(new Node("deliver", "Delivery package\nJava | CSV | Draw.io | charts | PDF reports | README | tests", 300, 800, 1000, 90,
                "#1F4E79", "#0B2E4F"));
        edges.add(new Edge("scenarios", "alloc", ""));
        edges.add(new Edge("scenarios", "sched", ""));
        edges.add(new Edge("alloc", "matrix", ""));
        edges.add(new Edge("sched", "matrix", ""));
        edges.add(new Edge("matrix", "metrics", "run"));
        edges.add(new Edge("matrix", "cost", "run"));
        edges.add(new Edge("metrics", "validate", ""));
        edges.add(new Edge("cost", "validate", ""));
        edges.add(new Edge("validate", "deliver", ""));
        return new Diagram("experiment-methodology", "Experiment Matrix and Evidence Chain", CANVAS_WIDTH, 950, nodes, edges);
    }

    private DiagramOutput write(final Diagram diagram, final Path outputDir) throws IOException {
        final Path drawio = outputDir.resolve(diagram.name + ".drawio");
        final Path svg = outputDir.resolve(diagram.name + ".svg");
        final Path png = outputDir.resolve(diagram.name + ".png");
        Files.writeString(drawio, drawioXml(diagram), StandardCharsets.UTF_8);
        Files.writeString(svg, svg(diagram), StandardCharsets.UTF_8);
        writePng(diagram, png);
        return new DiagramOutput(diagram.name, diagram.title, drawio, svg, png);
    }

    private static String drawioXml(final Diagram diagram) {
        final StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<mxfile host=\"CyberAgent\" modified=\"").append(Instant.now()).append("\" agent=\"CyberAgent\">\n");
        xml.append("  <diagram id=\"").append(attr(diagram.name)).append("\" name=\"")
                .append(attr(diagram.title)).append("\">\n");
        xml.append("    <mxGraphModel dx=\"1600\" dy=\"1000\" grid=\"1\" gridSize=\"10\" guides=\"1\" ")
                .append("tooltips=\"1\" connect=\"1\" arrows=\"1\" fold=\"1\" page=\"1\" pageScale=\"1\" ")
                .append("pageWidth=\"").append(diagram.width).append("\" pageHeight=\"").append(diagram.height)
                .append("\" math=\"0\" shadow=\"0\">\n");
        xml.append("      <root>\n        <mxCell id=\"0\"/>\n        <mxCell id=\"1\" parent=\"0\"/>\n");
        xml.append("        <mxCell id=\"title\" value=\"").append(attr(diagram.title))
                .append("\" style=\"text;html=1;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;")
                .append("fontSize=26;fontStyle=1;fontColor=#1F4E79;\" vertex=\"1\" parent=\"1\">")
                .append("<mxGeometry x=\"40\" y=\"20\" width=\"").append(diagram.width - 80)
                .append("\" height=\"55\" as=\"geometry\"/></mxCell>\n");
        for (Node node : diagram.nodes) {
            xml.append("        <mxCell id=\"").append(attr(node.id)).append("\" value=\"")
                    .append(attr(node.label)).append("\" style=\"rounded=1;whiteSpace=wrap;html=1;")
                    .append("fillColor=").append(node.fill).append(";strokeColor=").append(node.stroke)
                    .append(";fontColor=#ffffff;fontSize=15;fontStyle=1;spacing=8;arcSize=10;\" vertex=\"1\" parent=\"1\">")
                    .append("<mxGeometry x=\"").append(node.x).append("\" y=\"").append(node.y)
                    .append("\" width=\"").append(node.width).append("\" height=\"").append(node.height)
                    .append("\" as=\"geometry\"/></mxCell>\n");
        }
        for (Edge edge : diagram.edges) {
            xml.append("        <mxCell id=\"edge-").append(attr(edge.source)).append("-")
                    .append(attr(edge.target)).append("\" value=\"").append(attr(edge.label))
                    .append("\" style=\"edgeStyle=orthogonalEdgeStyle;rounded=1;orthogonalLoop=1;jettySize=auto;")
                    .append("html=1;endArrow=block;endFill=1;strokeColor=#5B6573;strokeWidth=2;")
                    .append("fontSize=12;labelBackgroundColor=#ffffff;\" edge=\"1\" parent=\"1\" source=\"")
                    .append(attr(edge.source)).append("\" target=\"").append(attr(edge.target))
                    .append("\"><mxGeometry relative=\"1\" as=\"geometry\"/></mxCell>\n");
        }
        xml.append("      </root>\n    </mxGraphModel>\n  </diagram>\n</mxfile>\n");
        return xml.toString();
    }

    private static String svg(final Diagram diagram) {
        final StringBuilder svg = new StringBuilder();
        svg.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(diagram.width)
                .append("\" height=\"").append(diagram.height).append("\" viewBox=\"0 0 ")
                .append(diagram.width).append(' ').append(diagram.height).append("\">\n");
        svg.append("<defs><marker id=\"arrow\" viewBox=\"0 0 10 10\" refX=\"9\" refY=\"5\" ")
                .append("markerWidth=\"7\" markerHeight=\"7\" orient=\"auto-start-reverse\">")
                .append("<path d=\"M 0 0 L 10 5 L 0 10 z\" fill=\"#5B6573\"/></marker>")
                .append("<filter id=\"shadow\" x=\"-10%\" y=\"-10%\" width=\"120%\" height=\"120%\">")
                .append("<feDropShadow dx=\"2\" dy=\"3\" stdDeviation=\"3\" flood-opacity=\"0.18\"/></filter></defs>\n");
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>\n");
        svg.append("<text x=\"40\" y=\"56\" font-family=\"DejaVu Sans, sans-serif\" font-size=\"28\" ")
                .append("font-weight=\"bold\" fill=\"#1F4E79\">").append(text(diagram.title)).append("</text>\n");
        final Map<String, Node> byId = new LinkedHashMap<>();
        diagram.nodes.forEach(node -> byId.put(node.id, node));
        for (Edge edge : diagram.edges) {
            final Node source = byId.get(edge.source);
            final Node target = byId.get(edge.target);
            if (source == null || target == null) {
                continue;
            }
            final double x1 = source.centerX();
            final double y1 = source.centerY();
            final double x2 = target.centerX();
            final double y2 = target.centerY();
            svg.append("<line x1=\"").append(fmt(x1)).append("\" y1=\"").append(fmt(y1))
                    .append("\" x2=\"").append(fmt(x2)).append("\" y2=\"").append(fmt(y2))
                    .append("\" stroke=\"#5B6573\" stroke-width=\"2\" marker-end=\"url(#arrow)\"/>\n");
            if (!edge.label.isBlank()) {
                final double mx = (x1 + x2) / 2;
                final double my = (y1 + y2) / 2 - 7;
                svg.append("<rect x=\"").append(fmt(mx - 64)).append("\" y=\"").append(fmt(my - 13))
                        .append("\" width=\"128\" height=\"22\" rx=\"4\" fill=\"#ffffff\" fill-opacity=\"0.88\"/>\n");
                svg.append("<text x=\"").append(fmt(mx)).append("\" y=\"").append(fmt(my + 4))
                        .append("\" text-anchor=\"middle\" font-family=\"DejaVu Sans, sans-serif\" ")
                        .append("font-size=\"12\" fill=\"#3B4552\">").append(text(edge.label)).append("</text>\n");
            }
        }
        for (Node node : diagram.nodes) {
            svg.append("<rect x=\"").append(node.x).append("\" y=\"").append(node.y)
                    .append("\" width=\"").append(node.width).append("\" height=\"").append(node.height)
                    .append("\" rx=\"10\" fill=\"").append(node.fill).append("\" stroke=\"")
                    .append(node.stroke).append("\" stroke-width=\"2\" filter=\"url(#shadow)\"/>\n");
            final List<String> lines = node.label.lines().toList();
            final int startY = node.y + node.height / 2 - (lines.size() - 1) * 10;
            for (int i = 0; i < lines.size(); i++) {
                svg.append("<text x=\"").append(node.centerX()).append("\" y=\"")
                        .append(startY + i * 20).append("\" text-anchor=\"middle\" ")
                        .append("dominant-baseline=\"middle\" font-family=\"DejaVu Sans, sans-serif\" ")
                        .append("font-size=\"").append(i == 0 ? 15 : 13).append("\" font-weight=\"")
                        .append(i == 0 ? "bold" : "normal").append("\" fill=\"#ffffff\">")
                        .append(text(lines.get(i))).append("</text>\n");
            }
        }
        svg.append("<text x=\"40\" y=\"").append(diagram.height - 18)
                .append("\" font-family=\"DejaVu Sans, sans-serif\" font-size=\"12\" fill=\"#666666\">")
                .append("Generated from project configuration and measured CloudSim Plus 8.0.0 results")
                .append("</text>\n</svg>\n");
        return svg.toString();
    }

    private static void writePng(final Diagram diagram, final Path output) throws IOException {
        final BufferedImage image = new BufferedImage(diagram.width, diagram.height, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, diagram.width, diagram.height);
            graphics.setColor(new Color(0x1F4E79));
            graphics.setFont(new Font("DejaVu Sans", Font.BOLD, 27));
            graphics.drawString(diagram.title, 40, 55);

            final Map<String, Node> byId = new LinkedHashMap<>();
            diagram.nodes.forEach(node -> byId.put(node.id, node));
            graphics.setStroke(new BasicStroke(2f));
            for (Edge edge : diagram.edges) {
                final Node source = byId.get(edge.source);
                final Node target = byId.get(edge.target);
                if (source == null || target == null) {
                    continue;
                }
                final int x1 = (int) source.centerX();
                final int y1 = (int) source.centerY();
                final int x2 = (int) target.centerX();
                final int y2 = (int) target.centerY();
                graphics.setColor(new Color(0x5B6573));
                graphics.draw(new Line2D.Double(x1, y1, x2, y2));
                drawArrow(graphics, x1, y1, x2, y2);
                if (!edge.label.isBlank()) {
                    final int mx = (x1 + x2) / 2;
                    final int my = (y1 + y2) / 2;
                    graphics.setFont(new Font("DejaVu Sans", Font.PLAIN, 12));
                    final FontMetrics metrics = graphics.getFontMetrics();
                    final int labelWidth = metrics.stringWidth(edge.label) + 10;
                    graphics.setColor(new Color(255, 255, 255, 225));
                    graphics.fillRoundRect(mx - labelWidth / 2, my - 18, labelWidth, 21, 5, 5);
                    graphics.setColor(new Color(0x3B, 0x45, 0x52));
                    graphics.drawString(edge.label, mx - labelWidth / 2 + 5, my - 3);
                }
            }
            for (Node node : diagram.nodes) {
                graphics.setColor(Color.decode(node.fill));
                graphics.fillRoundRect(node.x, node.y, node.width, node.height, 12, 12);
                graphics.setColor(Color.decode(node.stroke));
                graphics.setStroke(new BasicStroke(2f));
                graphics.drawRoundRect(node.x, node.y, node.width, node.height, 12, 12);
                final List<String> lines = node.label.lines().toList();
                int fontStyle = Font.BOLD;
                int fontSize = 15;
                for (int i = 0; i < lines.size(); i++) {
                    final String line = lines.get(i);
                    graphics.setFont(new Font("DejaVu Sans", fontStyle, fontSize));
                    final FontMetrics metrics = graphics.getFontMetrics();
                    while (metrics.stringWidth(line) > node.width - 18 && fontSize > 9) {
                        fontSize--;
                        graphics.setFont(new Font("DejaVu Sans", fontStyle, fontSize));
                    }
                    final int textWidth = graphics.getFontMetrics().stringWidth(line);
                    final int y = node.y + node.height / 2 + (i - (lines.size() - 1) / 2) * 20 + 5;
                    final int textX = (int) (node.centerX() - textWidth / 2.0);
                    graphics.setColor(new Color(255, 255, 255, 235));
                    graphics.drawString(line, textX + 1, y + 1);
                    graphics.setColor(Color.WHITE);
                    graphics.drawString(line, textX, y);
                    fontStyle = Font.PLAIN;
                    fontSize = 13;
                }
            }
            graphics.setColor(new Color(0x66, 0x66, 0x66));
            graphics.setFont(new Font("DejaVu Sans", Font.PLAIN, 12));
            graphics.drawString("Generated from project configuration and measured CloudSim Plus 8.0.0 results",
                    40, diagram.height - 18);
        } finally {
            graphics.dispose();
        }
        if (!ImageIO.write(image, "png", output.toFile())) {
            throw new IOException("No PNG writer available for " + output);
        }
    }

    private static void drawArrow(
            final Graphics2D graphics,
            final int x1,
            final int y1,
            final int x2,
            final int y2) {
        final double angle = Math.atan2(y2 - y1, x2 - x1);
        final int size = 10;
        final Polygon arrow = new Polygon();
        arrow.addPoint(x2, y2);
        arrow.addPoint((int) (x2 - size * Math.cos(angle - Math.PI / 6)),
                (int) (y2 - size * Math.sin(angle - Math.PI / 6)));
        arrow.addPoint((int) (x2 - size * Math.cos(angle + Math.PI / 6)),
                (int) (y2 - size * Math.sin(angle + Math.PI / 6)));
        graphics.fillPolygon(arrow);
    }

    private static String attr(final String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("\n", "&#xa;");
    }

    private static String text(final String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String trim(final double value) {
        if (value == Math.rint(value)) {
            return String.format(Locale.US, "%.0f", value);
        }
        return String.format(Locale.US, "%.1f", value);
    }

    private static String fmt(final double value) {
        return String.format(Locale.US, "%.1f", value);
    }

    private record Node(
            String id,
            String label,
            int x,
            int y,
            int width,
            int height,
            String fill,
            String stroke) {
        double centerX() {
            return x + width / 2.0;
        }

        double centerY() {
            return y + height / 2.0;
        }
    }

    private record Edge(String source, String target, String label) {
    }

    private record Diagram(String name, String title, int width, int height, List<Node> nodes, List<Edge> edges) {
    }
}
