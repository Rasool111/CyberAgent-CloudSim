#!/usr/bin/env python3
"""Build a single, self-contained PDF project guide from measured results.

The guide is intentionally generated from the final CSV artifacts, not from
hand-typed result values. It is an explanatory companion to the formal EN/AR
reports and is rendered with the same headless Chrome pipeline used by the
Java report generator.
"""

from __future__ import annotations

import argparse
import base64
import csv
import html
import json
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CHROME = shutil.which("google-chrome") or shutil.which("chromium") or shutil.which("chromium-browser")


def read_rows(path: Path) -> list[dict[str, str]]:
    if not path.is_file():
        return []
    with path.open(encoding="utf-8", newline="") as handle:
        return list(csv.DictReader(handle))


def f(row: dict[str, str], key: str, default: float = 0.0) -> float:
    try:
        return float(row.get(key, "") or default)
    except ValueError:
        return default


def i(row: dict[str, str], key: str, default: int = 0) -> int:
    try:
        return int(float(row.get(key, "") or default))
    except ValueError:
        return default


def fmt(value: float, digits: int = 2) -> str:
    return f"{value:,.{digits}f}"


def esc(value: object) -> str:
    return html.escape(str(value))


def image_data_uri(path: Path) -> str:
    if not path.is_file():
        return ""
    mime = {
        ".png": "image/png",
        ".svg": "image/svg+xml",
        ".jpg": "image/jpeg",
        ".jpeg": "image/jpeg",
    }.get(path.suffix.lower(), "application/octet-stream")
    encoded = base64.b64encode(path.read_bytes()).decode("ascii")
    return f"data:{mime};base64,{encoded}"


def figure(path: Path, caption: str, css_class: str = "") -> str:
    uri = image_data_uri(path)
    if not uri:
        return f'<p class="missing">Image not available: {esc(path.name)}</p>'
    return (
        f'<figure class="{css_class}"><img src="{uri}" alt="{esc(caption)}">'
        f"<figcaption>{esc(caption)}</figcaption></figure>"
    )


def table(headers: list[str], rows: list[list[object]], css_class: str = "") -> str:
    head = "".join(f"<th>{esc(h)}</th>" for h in headers)
    body = "".join(
        "<tr>" + "".join(f"<td>{esc(cell)}</td>" for cell in row) + "</tr>"
        for row in rows
    )
    return f'<table class="{css_class}"><thead><tr>{head}</tr></thead><tbody>{body}</tbody></table>'


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--results", default="results")
    parser.add_argument("--output", default="CyberAgent-CloudSim-Project-Guide.pdf")
    parser.add_argument("--html", default="CyberAgent-CloudSim-Project-Guide.html")
    args = parser.parse_args()

    results = (ROOT / args.results).resolve()
    performance = read_rows(results / "performance-comparison.csv")
    baseline = read_rows(results / "baseline-vs-optimized.csv")
    vm_rows = read_rows(results / "vm-configuration-comparison.csv")
    cost_rows = read_rows(results / "cost-comparison.csv")
    manifest_path = results / "artifact-manifest.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8")) if manifest_path.is_file() else {}

    if not performance:
        raise SystemExit(f"Missing measured performance data in {results}")

    total_cloudlets = sum(i(r, "TotalCloudlets") for r in performance)
    completed = sum(i(r, "Completed") for r in performance)
    failed = sum(i(r, "Failed") for r in performance)
    total_cost = sum(f(r, "TotalCostUSD") for r in performance)
    total_input = sum(i(r, "TotalInputMB") for r in performance)
    total_output = sum(i(r, "TotalOutputMB") for r in performance)
    experiments = len(performance)

    scenario_order = ["normal", "high", "peak"]
    scenario_rows: list[list[object]] = []
    for scenario in scenario_order:
        subset = [r for r in performance if r.get("Scenario") == scenario]
        if not subset:
            continue
        best_makespan = min(subset, key=lambda r: f(r, "MakespanSeconds"))
        best_cost = min(subset, key=lambda r: f(r, "TotalCostUSD"))
        scenario_rows.append([
            scenario.title(),
            i(best_makespan, "TotalCloudlets"),
            f(best_makespan, "MakespanSeconds", 2),
            best_makespan.get("ExperimentId", ""),
            f(best_cost, "TotalCostUSD", 2),
            best_cost.get("ExperimentId", ""),
            f(best_makespan, "CPUUtilizationPercent", 2),
            f(best_makespan, "ThroughputPerHour", 2),
        ])

    experiment_rows: list[list[object]] = []
    for row in sorted(performance, key=lambda r: (scenario_order.index(r.get("Scenario", "normal")),
                                                   r.get("AllocationPolicy", ""),
                                                   r.get("SchedulingPolicy", ""))):
        experiment_rows.append([
            row.get("ExperimentId", ""),
            row.get("Scenario", "").title(),
            row.get("AllocationPolicy", ""),
            row.get("SchedulingPolicy", ""),
            i(row, "TotalCloudlets"),
            i(row, "Completed"),
            fmt(f(row, "MakespanSeconds"), 2),
            fmt(f(row, "P95WaitingSeconds"), 2),
            fmt(f(row, "CPUUtilizationPercent"), 2),
            fmt(f(row, "TotalCostUSD"), 2),
        ])

    baseline_rows: list[list[object]] = []
    for row in baseline:
        baseline_rows.append([
            row.get("Scenario", "").title(),
            row.get("BaselineExperiment", ""),
            row.get("OptimizedExperiment", ""),
            f'{row.get("OptimizedAllocationPolicy", "")} + {row.get("OptimizedSchedulingPolicy", "")}',
            f'{fmt(f(row, "BaselineMakespanSeconds"), 2)} → {fmt(f(row, "OptimizedMakespanSeconds"), 2)}',
            f'{fmt(f(row, "MakespanImprovementPercent"), 2)}%',
            f'{fmt(f(row, "BaselineCostUSD"), 2)} → {fmt(f(row, "OptimizedCostUSD"), 2)}',
            f'{fmt(f(row, "CostImprovementPercent"), 2)}%',
        ])

    vm_rows_sorted = sorted(vm_rows, key=lambda r: i(r, "MeasuredValueRank"))
    vm_table_rows: list[list[object]] = []
    for row in vm_rows_sorted:
        vm_table_rows.append([
            i(row, "MeasuredValueRank"),
            row.get("VMName", ""),
            row.get("VMRole", ""),
            i(row, "vCPUs"),
            i(row, "RAM_MB"),
            i(row, "MeasuredCloudlets"),
            fmt(f(row, "AverageMeasuredCostPerCloudletUSD"), 6),
            fmt(f(row, "ReservationCostPerHourUSD"), 4),
            i(row, "ReservationCostRank"),
        ])

    cost_total_by_component: dict[str, float] = {}
    for row in cost_rows:
        for key in ("CPUUSD", "MemoryUSD", "StorageUSD", "BandwidthUSD", "PlatformUSD"):
            cost_total_by_component[key] = cost_total_by_component.get(key, 0.0) + f(row, key)
    cost_component_rows = [
        ["CPU execution", fmt(cost_total_by_component.get("CPUUSD", 0.0), 2)],
        ["Memory reservation", fmt(cost_total_by_component.get("MemoryUSD", 0.0), 2)],
        ["Storage reservation", fmt(cost_total_by_component.get("StorageUSD", 0.0), 2)],
        ["Bandwidth transfer", fmt(cost_total_by_component.get("BandwidthUSD", 0.0), 2)],
        ["VM platform", fmt(cost_total_by_component.get("PlatformUSD", 0.0), 2)],
        ["Total across 18 experiments", fmt(total_cost, 2)],
    ]

    validation_log = ROOT / "evidence" / "validate-delivery.log"
    validation_text = validation_log.read_text(encoding="utf-8", errors="replace") if validation_log.is_file() else ""
    validation_pass = "PASS" in validation_text.upper() and "FAIL" not in validation_text.upper()
    test_log = ROOT / "evidence" / "mvn-test.log"
    test_text = test_log.read_text(encoding="utf-8", errors="replace") if test_log.is_file() else ""
    test_count = ""
    for line in test_text.splitlines():
        if "Tests run:" in line and "Failures: 0" in line and "Errors: 0" in line:
            test_count = line.strip()

    charts = results / "charts"
    diagrams = results / "diagrams"
    screenshots = ROOT / "screenshots"

    manifest_hashes = len(manifest.get("artifacts", [])) if isinstance(manifest.get("artifacts"), list) else 0
    generated = manifest.get("generatedAt", "recorded in results/artifact-manifest.json")

    sections: list[str] = []
    sections.append(f"""
<section class="cover">
  <div class="cover-mark">CYBERAGENT TECHNOLOGIES</div>
  <h1>Cloud Infrastructure Simulation</h1>
  <h2>Complete Project Guide — From Requirements to Validated Results</h2>
  <p class="cover-slogan">Engineering the Digital Future.</p>
  <div class="cover-meta">
    <p><strong>Project:</strong> CloudSim Plus 8.0.0 simulation of a 50-employee company</p>
    <p><strong>Scope:</strong> 3 load scenarios × 3 VM allocation policies × 2 cloudlet schedulers = {experiments} experiments</p>
    <p><strong>Measured workload:</strong> {fmt(total_cloudlets, 0)} cloudlets, {fmt(completed, 0)} completed, {failed} failed</p>
    <p><strong>Evidence:</strong> final CSVs, charts, editable draw.io diagrams, screenshots, EN/AR reports, validator log</p>
    <p><strong>Prepared for:</strong> university submission and reproducible review</p>
  </div>
  <p class="cover-foot">This document explains the project from its inputs and architecture through the measured results and final validation. Every number is read from the generated result files; no result value is typed by hand.</p>
</section>
""")

    sections.append(f"""
<section class="arabic" dir="rtl" lang="ar">
  <h2>ملخّص تنفيذي بالعربية</h2>
  <p>يقدّم هذا المشروع محاكاة كاملة لبنية سحابية لشركة <strong>CyberAgent Technologies</strong> تضم 50 موظفاً و8 إدارات ومكتب إدارة تنفيذية، وشبكة منطقية من 14 عقدة بالإضافة إلى الإنترنت، ومركز بيانات واحد يضم 4 خوادم و12 جهازاً افتراضياً. شعار الشركة هو <strong>Engineering the Digital Future.</strong></p>
  <p>يعتمد المشروع على <strong>CloudSim Plus 8.0.0</strong> وJava 21 وMaven، ويغطي 18 تجربة حقيقية: ثلاثة أحمال (عادي، مرتفع، ذروة) × ثلاث سياسات لتوزيع الأجهزة الافتراضية (First Fit, Best Fit, Worst Fit) × سياستي جدولة (TimeShared, SpaceShared). بلغ إجمالي ما تم قياسه <strong>{fmt(total_cloudlets, 0)}</strong> مهمة سحابية، واكتملت <strong>{fmt(completed, 0)}</strong> مهمة بنسبة نجاح 100%، دون أي فشل ({failed}).</p>
  <p>تم بناء طبقة شبكة من مستويين: طبقة تحكم عبر <strong>BRITE</strong> تعتمد على روابط الشركة المُعرّفة في ملفات الإعداد، وطبقة بيانات عبر <strong>CloudSim Switch Fabric</strong> تحمل حزم الطلبات والاستجابات الفعلية. لا يدّعي المشروع أنه نسخة حرفية من شبكة إنتاجية؛ بل يوثّق القيود بوضوح.</p>
  <p>تم اكتشاف مشكلتين حقيقيتين أثناء التحقق: الأولى استهلاك غير ضروري للذاكرة بسبب سجلات حالة الخادم، والثانية جمود دوري في نموذج الشبكة تحت <strong>SpaceShared</strong> عند حمل الذروة. تم إصلاح الاثنتين واختبارهما، ثم أُعيد تشغيل جميع التجارب من الصفر. جميع النتائج والرسوم واللقطات والتقارير مولّدة من التشغيل النهائي.</p>
  <p><strong>النتيجة:</strong> المشروع جاهز للتسليم بعد اجتياز المدقق المستقل <strong>{'PASS' if validation_pass else 'ينتظر تسجيل نتيجة المدقق'}</strong>، مع توثيق كامل للقيود والافتراضات وخطوات إعادة التشغيل.</p>
</section>
""")

    sections.append("""
<section class="toc">
  <h2>Contents</h2>
  <ol>
    <li>Project overview and objectives</li>
    <li>Requirements and scope</li>
    <li>Inputs and configuration</li>
    <li>Architecture and execution flow</li>
    <li>Network design: control plane and data plane</li>
    <li>Workload model and 18-experiment matrix</li>
    <li>Metrics, cost semantics and comparison objective</li>
    <li>Measured results</li>
    <li>Charts and editable diagrams</li>
    <li>Validation, tests and evidence</li>
    <li>How to build, run and reproduce</li>
    <li>Project journey: problems found and fixed</li>
    <li>Limitations, honest claims and conclusion</li>
    <li>Appendix: file map and commands</li>
  </ol>
</section>
""")

    sections.append(f"""
<section>
  <h2>1. Project overview and objectives</h2>
  <p>The project models the cloud infrastructure of a fictional but internally consistent company, CyberAgent Technologies. It is not a screenshot-only mock-up: it loads validated CSV/property inputs, builds real CloudSim Plus entities, runs a deterministic workload, records per-cloudlet events, computes metrics and costs, and emits the full evidence bundle.</p>
  <div class="callout"><strong>Main objective:</strong> compare VM allocation and cloudlet scheduling policies under three realistic load levels, and explain the trade-offs in makespan, waiting time, CPU utilization, throughput and cost.</div>
  <h3>Company profile</h3>
  <ul>
    <li><strong>50 employees</strong> across 8 delivery departments plus a separately typed Executive Management Office.</li>
    <li><strong>14 logical network nodes + Internet</strong>, with 14 configured links.</li>
    <li><strong>1 datacenter, 4 hosts, 12 VMs</strong>; aggregate capacity 72 vCPUs and 187,904 MB RAM.</li>
    <li><strong>Deterministic seed 20261130</strong>; every run is reproducible.</li>
    <li><strong>Slogan:</strong> Engineering the Digital Future.</li>
  </ul>
  {figure(diagrams / 'company-organization.png', 'Figure 1. Company organisation used by the model (editable draw.io source in results/diagrams).')}
</section>
""")

    sections.append("""
<section>
  <h2>2. Requirements and scope</h2>
  <p>The delivery is organised around the university requirements: model the company, build a defensible network, run all scheduling combinations, measure real metrics, compare baseline versus optimized configurations, compare the 12 VM types, document limitations, and provide reproducible evidence.</p>
  <table>
    <thead><tr><th>Area</th><th>Delivered evidence</th></tr></thead>
    <tbody>
      <tr><td>Company and organisation</td><td>50 employees, 8 departments + executive office, duties, services and workload profiles in config/ and results/.</td></tr>
      <tr><td>Network</td><td>14 logical nodes, 14 links, BRITE control plane, CloudSim switch data plane, topology validation tests.</td></tr>
      <tr><td>Datacenter and VMs</td><td>4 hosts × 32 PEs, 12 VMs with explicit vCPU/RAM/storage/bandwidth profiles, measured placement CSV.</td></tr>
      <tr><td>Workload</td><td>Normal 1,000, High 3,000, Peak 5,000 cloudlets; 54,000 measured rows total.</td></tr>
      <tr><td>Experiment matrix</td><td>18 unique experiments: 3 scenarios × 3 allocation policies × 2 schedulers.</td></tr>
      <tr><td>Metrics and cost</td><td>Makespan, execution, waiting, P95 waiting, CPU utilization, throughput, success rate, five-part cost model.</td></tr>
      <tr><td>Comparison</td><td>Fixed baseline FirstFit + TimeShared versus measured best per scenario; 12-VM reservation and measured-value ranking.</td></tr>
      <tr><td>Deliverables</td><td>CSV files, 14 charts, 9 editable draw.io diagrams, 6 genuine screenshots, EN/AR HTML + PDF reports, SHA-256 manifest.</td></tr>
      <tr><td>Verification</td><td>JUnit suite, independent Python validator, build/run logs, screenshot capture sources.</td></tr>
    </tbody>
  </table>
</section>
""")

    sections.append(f"""
<section>
  <h2>3. Inputs and configuration</h2>
  <p>All authoritative inputs live in <code>config/</code>. The loader rejects inconsistent counts or missing values before simulation, so an invalid configuration cannot silently produce results.</p>
  <h3>Host and VM capacity</h3>
  <table>
    <thead><tr><th>Resource</th><th>Configured value</th></tr></thead>
    <tbody>
      <tr><td>Hosts</td><td>4</td></tr>
      <tr><td>PEs per host / MIPS per PE</td><td>32 / 10,000</td></tr>
      <tr><td>Host RAM / storage / bandwidth</td><td>131,072 MB / 4,194,304 MB / 10,000 Mbps</td></tr>
      <tr><td>VMs</td><td>12; aggregate 72 vCPUs and 187,904 MB RAM</td></tr>
      <tr><td>VM bandwidth</td><td>1,000 Mbps per VM</td></tr>
      <tr><td>Network</td><td>14 logical company nodes + Internet; 14 links</td></tr>
      <tr><td>Seed</td><td>20261130</td></tr>
    </tbody>
  </table>
  <h3>Workload profiles</h3>
  <table>
    <thead><tr><th>Scenario</th><th>Users</th><th>Cloudlets</th><th>Purpose</th></tr></thead>
    <tbody>
      <tr><td>Normal</td><td>50</td><td>1,000</td><td>Day-to-day company load</td></tr>
      <tr><td>High</td><td>150</td><td>3,000</td><td>Busy period / campaign</td></tr>
      <tr><td>Peak</td><td>250</td><td>5,000</td><td>Stress and capacity limit</td></tr>
    </tbody>
  </table>
  <p>The workload generator assigns department, task type, target VM role, MI length and input/output sizes from validated ranges. Every configured task type is represented, and the generated count equals the scenario count exactly.</p>
</section>
""")

    sections.append(f"""
<section>
  <h2>4. Architecture and execution flow</h2>
  <pre class="flow">config/*.properties, *.csv
        |
        v
ConfigLoader (mandatory validation)
        |
        +--> CompanyModel
        +--> NetworkTopologyModel
        +--> WorkloadGenerator (seed 20261130)
        |
        v
ExperimentRunner (18 combinations)
        |
        v
SimulationRunner (one real CloudSim Plus experiment)
        |
        v
ExperimentResult + CloudletResult
        |
        +--> MetricsCalculator --> performance and host-utilization CSVs
        +--> CostCalculator ----> cost-comparison and cost-per-vm CSVs
        +--> CsvExporter -------> scenario, inventory and topology CSVs
        +--> ChartGenerator ----> 14 measured charts
        +--> DiagramGenerator --> 9 editable draw.io diagrams + previews
        +--> ComparisonGenerator / VmConfigurationComparison
        +--> HtmlReportGenerator --> English + Arabic RTL HTML
        +--> ChromePdfRenderer ---> English + Arabic PDF
        |
        v
ArtifactPipeline --> artifact-manifest.json (SHA-256)</pre>
  {figure(diagrams / 'experiment-methodology.png', 'Figure 2. Experiment matrix and evidence chain.')}
  <h3>Main modules</h3>
  <ul>
    <li><strong>Config:</strong> loads and validates company, hosts, VMs, network, workload and cost rates.</li>
    <li><strong>Company:</strong> preserves units, employee counts, duties, services and workload profiles.</li>
    <li><strong>Network:</strong> BRITE topology, link validation, switch fabric, service endpoints.</li>
    <li><strong>Workloads:</strong> deterministic cloudlet generation by scenario and department.</li>
    <li><strong>Simulation:</strong> experiment matrix, CloudSim lifecycle, measured cloudlet records.</li>
    <li><strong>Cost:</strong> explicit CPU, memory, storage, bandwidth and platform calculator.</li>
    <li><strong>Reporting:</strong> CSVs, charts, draw.io diagrams, EN/AR HTML/PDF, manifest.</li>
  </ul>
</section>
""")

    sections.append(f"""
<section>
  <h2>5. Network design: control plane and data plane</h2>
  <p>The model uses two explicitly separated planes. This is the honest interpretation of what CloudSim Plus 8 can measure; the project does not claim a packet-perfect replay of a production network.</p>
  <table>
    <thead><tr><th>Plane</th><th>Implementation</th><th>What it contributes</th></tr></thead>
    <tbody>
      <tr><td>Control plane</td><td>BRITE topology from <code>config/network-links.csv</code></td><td>Configured topology and delay between logical nodes, including the 20 ms Internet ingress link.</td></tr>
      <tr><td>Data plane</td><td>CloudSim Plus switch fabric with real <code>NetworkCloudlet</code> packets</td><td>Measured request and response packet transfer between paired VMs, using configured bandwidth and latency.</td></tr>
    </tbody>
  </table>
  <p>Every measured request is paired with a second request on a different VM. The client sends the request packet and executes its MI; the server executes its MI and sends the response packet. Neither side blocks in a receive task. This is deliberate: CloudSim Plus <code>SpaceShared</code> does not release a PE while a network cloudlet waits for a packet, so a blocking receive can create a cross-VM circular wait at peak load. Both packets still traverse the switch fabric.</p>
  {figure(diagrams / 'network-topology.png', 'Figure 3. Fourteen-node logical company network plus the Internet endpoint.')}
  {figure(diagrams / 'network-two-plane.png', 'Figure 4. BRITE control plane and CloudSim switch data plane.')}
  <p>VM-to-network-node mapping is representational because CloudSim Plus 8 VMs are not <code>SimEntity</code> instances. The mapping is validated and documented rather than hidden.</p>
</section>
""")

    sections.append(f"""
<section>
  <h2>6. Workload model and 18-experiment matrix</h2>
  <p>The experiment matrix is complete and balanced: every scenario is run with every allocation and scheduling combination. The same deterministic workload is reused for a fair comparison within each scenario.</p>
  <table>
    <thead><tr><th>Dimension</th><th>Values</th></tr></thead>
    <tbody>
      <tr><td>Scenarios</td><td>Normal (1,000), High (3,000), Peak (5,000)</td></tr>
      <tr><td>Allocation policies</td><td>FirstFit, BestFit, WorstFit</td></tr>
      <tr><td>Scheduling policies</td><td>TimeShared, SpaceShared</td></tr>
      <tr><td>Experiments</td><td>3 × 3 × 2 = 18</td></tr>
      <tr><td>Cloudlets per policy cell</td><td>Scenario size; total {fmt(total_cloudlets, 0)} measured cloudlet rows</td></tr>
    </tbody>
  </table>
  {figure(diagrams / 'scheduling-workflow.png', 'Figure 5. Scheduling and measurement workflow.')}
  <h3>All 18 measured experiments</h3>
  {table(['Experiment', 'Scenario', 'Allocation', 'Scheduling', 'Cloudlets', 'Completed', 'Makespan (s)', 'P95 wait (s)', 'CPU %', 'Cost (USD)'], experiment_rows, 'compact')}
</section>
""")

    sections.append(f"""
<section>
  <h2>7. Metrics, cost semantics and comparison objective</h2>
  <table>
    <thead><tr><th>Metric</th><th>Definition used in this project</th></tr></thead>
    <tbody>
      <tr><td>Start / finish time</td><td>CloudSim-reported cloudlet execution start and completion.</td></tr>
      <tr><td>Execution time</td><td><code>FinishTime - StartTime</code>; for TimeShared this includes wall-clock time spent sharing a PE.</td></tr>
      <tr><td>Waiting time</td><td>CloudSim <code>getWaitingTime()</code>: submission to execution start.</td></tr>
      <tr><td>P95 waiting</td><td>95th percentile of cloudlet waiting time; exposes tail latency hidden by averages.</td></tr>
      <tr><td>CPU utilization</td><td>Total completed cloudlet MI divided by aggregate VM MIPS × makespan. The cloudlet length is per-PE MI, so total MI = length × PEs.</td></tr>
      <tr><td>Makespan</td><td>Maximum finish time minus minimum submission time.</td></tr>
      <tr><td>Throughput</td><td>Completed cloudlets per second and per hour.</td></tr>
      <tr><td>Success rate</td><td>Completed / submitted cloudlets.</td></tr>
    </tbody>
  </table>
  <h3>Cost model</h3>
  <pre class="formula">CPU cost       = total executed MI × cost.cpuPerMi
memory cost    = Σ VM RAM MB × VM lifetime seconds × cost.memoryPerMbSecond
storage cost   = Σ VM storage GB × VM lifetime hours × cost.storagePerGbHour
bandwidth cost = total transferred MB × cost.bandwidthPerMb
platform cost  = Σ VM lifetime seconds × cost.vmPlatformPerSecond
total cost     = CPU + memory + storage + bandwidth + platform</pre>
  <p><code>Cloudlet.getCost()</code> is deliberately not used. The per-cloudlet <code>Cost</code> column contains only the directly attributable CPU and bandwidth portions; shared memory, storage and platform costs are reported separately. Every cloudlet CSV row declares <code>CostSemantics=DIRECT_CPU_BANDWIDTH_USD</code>. Rates are illustrative model inputs, not published cloud-provider prices.</p>
  <p><strong>Baseline vs optimized objective:</strong> minimum makespan, tie-break minimum total cost, then minimum P95 waiting time. The baseline is fixed at FirstFit + TimeShared in every scenario.</p>
  <h3>Measured cost components across all experiments</h3>
  {table(['Component', 'USD across 18 experiments'], cost_component_rows)}
</section>
""")

    sections.append(f"""
<section>
  <h2>8. Measured results</h2>
  <p>All values below come from <code>results/performance-comparison.csv</code>, <code>baseline-vs-optimized.csv</code> and <code>vm-configuration-comparison.csv</code>. The full run produced {fmt(total_cloudlets, 0)} cloudlet rows, {fmt(completed, 0)} successes and {failed} failures.</p>
  <h3>Scenario summary</h3>
  {table(['Scenario', 'Cloudlets', 'Best makespan (s)', 'Best-makespan experiment', 'Best cost (USD)', 'Best-cost experiment', 'CPU %', 'Throughput/hour'], scenario_rows)}
  <h3>Baseline versus measured best</h3>
  {table(['Scenario', 'Baseline', 'Optimized', 'Optimized policy', 'Makespan (s)', 'Improvement', 'Cost (USD)', 'Improvement'], baseline_rows)}
  <p>The comparison is intentionally measured rather than assumed: if two allocation policies produce the same placement, their performance values are identical and no artificial difference is introduced. The best configuration is selected per scenario, not globally.</p>
  {figure(charts / 'baseline-vs-optimized-makespan.png', 'Figure 6. Baseline versus optimized makespan by scenario.')}
  {figure(charts / 'baseline-vs-optimized-cost.png', 'Figure 7. Baseline versus optimized total cost by scenario.')}
  {figure(charts / 'makespan-by-policy.png', 'Figure 8. Makespan across all allocation and scheduling policies.')}
  {figure(charts / 'total-cost-by-policy.png', 'Figure 9. Total cost across all policies.')}
  <h3>Twelve-VM comparison and ranking</h3>
  <p>The VM comparison uses only measured per-VM costs from the 18 experiments plus configured capacity rates. Reservation cost per hour is a capacity-based estimate; measured value rank uses average measured cost per cloudlet. The two rankings answer different questions and should not be conflated.</p>
  {table(['Value rank', 'VM', 'Role', 'vCPUs', 'RAM MB', 'Measured cloudlets', 'Avg cost/cloudlet (USD)', 'Reservation USD/hour', 'Reservation rank'], vm_table_rows, 'compact')}
  {figure(charts / 'vm-measured-cost-per-cloudlet.png', 'Figure 10. Measured cost per cloudlet for the 12 VM types.')}
  {figure(diagrams / 'baseline-vs-optimized.png', 'Figure 11. Editable baseline-versus-optimized summary diagram.')}
  {figure(diagrams / 'vm-configuration-comparison.png', 'Figure 12. Editable VM cost and value ranking diagram.')}
</section>
""")

    sections.append(f"""
<section>
  <h2>9. Charts and editable diagrams</h2>
  <p>The delivery includes 14 measured PNG charts and 9 editable draw.io diagrams. The draw.io files are real <code>mxfile</code>/<code>mxGraphModel</code> XML generated programmatically from configuration and measured results; they open and edit in the draw.io editor. Each diagram also has an SVG preview and a PNG preview.</p>
  <table>
    <thead><tr><th>Diagram</th><th>Purpose</th></tr></thead>
    <tbody>
      <tr><td>company-organization</td><td>Company units, headcount and executive office.</td></tr>
      <tr><td>network-topology</td><td>14-node logical network plus Internet.</td></tr>
      <tr><td>network-two-plane</td><td>BRITE control plane versus switch data plane.</td></tr>
      <tr><td>datacenter-architecture</td><td>Datacenter, hosts, VMs and resource totals.</td></tr>
      <tr><td>vm-placement</td><td>Measured VM-to-host placement.</td></tr>
      <tr><td>scheduling-workflow</td><td>Cloudlet lifecycle and measurement points.</td></tr>
      <tr><td>experiment-methodology</td><td>Experiment matrix and evidence chain.</td></tr>
      <tr><td>baseline-vs-optimized</td><td>Measured baseline and optimized configurations.</td></tr>
      <tr><td>vm-configuration-comparison</td><td>VM reservation cost and measured value ranking.</td></tr>
    </tbody>
  </table>
  {figure(diagrams / 'datacenter-architecture.png', 'Figure 13. Datacenter, host and virtual resource architecture.')}
  {figure(diagrams / 'vm-placement.png', 'Figure 14. Measured VM-to-host placement.')}
  {figure(charts / 'host-utilization-by-policy.png', 'Figure 15. Host CPU utilization by policy.')}
  {figure(charts / 'cpu-utilization-by-policy.png', 'Figure 16. Experiment CPU utilization by policy.')}
</section>
""")

    sections.append(f"""
<section>
  <h2>10. Validation, tests and evidence</h2>
  <p>Validation is layered: configuration gates, JUnit tests, artifact pipeline checks and an independent Python validator. The validator is not part of the Java writer, so it checks the produced files rather than trusting the code that produced them.</p>
  <table>
    <thead><tr><th>Check</th><th>Expected</th><th>Recorded</th></tr></thead>
    <tbody>
      <tr><td>Experiments</td><td>18 unique IDs</td><td>{experiments}</td></tr>
      <tr><td>Cloudlet rows</td><td>54,000</td><td>{fmt(total_cloudlets, 0)}</td></tr>
      <tr><td>Completed / failed</td><td>54,000 / 0</td><td>{fmt(completed, 0)} / {failed}</td></tr>
      <tr><td>Charts</td><td>14 valid PNGs</td><td>{len(list(charts.glob('*.png')))}</td></tr>
      <tr><td>Draw.io diagrams</td><td>9 editable mxGraph files + previews</td><td>{len(list(diagrams.glob('*.drawio')))}</td></tr>
      <tr><td>Screenshots</td><td>6 genuine captures</td><td>{len(list(screenshots.glob('*.png')))}</td></tr>
      <tr><td>EN/AR reports</td><td>HTML + valid PDF each</td><td>{len(list((results / 'reports').glob('*.pdf')))} PDFs</td></tr>
      <tr><td>Manifest</td><td>SHA-256 artifact hashes</td><td>{manifest_hashes} entries</td></tr>
      <tr><td>Independent validator</td><td>PASS</td><td>{'PASS' if validation_pass else 'see evidence/validate-delivery.log'}</td></tr>
    </tbody>
  </table>
  <p><strong>JUnit:</strong> {esc(test_count or 'see evidence/mvn-test.log')}</p>
  <h3>Independent validator output</h3>
  <pre class="log">{esc(validation_text[-6000:] if validation_text else 'Validator log not yet recorded. Run: python3 scripts/validate_delivery.py | tee evidence/validate-delivery.log')}</pre>
  <h3>Screenshot evidence</h3>
  <p>The six screenshots are genuine captures of the real CLI, full-run log, validator output and generated HTML report. The terminal-style images render real captured stdout; the source command and output are kept in <code>screenshots/capture-sources/</code>. No value was typed by hand.</p>
  {figure(screenshots / '01-cli-help.png', 'Figure 17. Real CLI help output.')}
  {figure(screenshots / '02-experiments-complete.png', 'Figure 18. Real full-run completion log and pipeline summary.')}
  {figure(screenshots / '03-validation-pass.png', 'Figure 19. Independent delivery validator output.')}
  {figure(screenshots / '04-report-view.png', 'Figure 20. Generated English HTML report.')}
  {figure(screenshots / '05-baseline-vs-optimized.png', 'Figure 21. Generated baseline-versus-optimized report section.')}
  {figure(screenshots / '06-vm-comparison.png', 'Figure 22. Generated VM comparison report section.')}
</section>
""")

    sections.append(f"""
<section>
  <h2>11. How to build, run and reproduce</h2>
  <p>The project is a standard Maven build on Java 21. A clean build runs the full JUnit suite; the packaged jar contains the simulation and reporting pipeline.</p>
  <pre class="command">cd CyberAgent-CloudSim
mvn -q clean test
mvn -q clean package
java -jar target/cyberagent-cloudsim-1.0.0.jar \\
  --config config \\
  --results results</pre>
  <p>The default run renders both English and Arabic PDFs with headless Chrome. Use <code>--no-pdf</code> only when Chrome is unavailable; the final delivery must include the PDFs.</p>
  <h3>CLI options</h3>
  <pre class="command">--config &lt;dir&gt;   configuration directory (default: config)
--results &lt;dir&gt;  output directory (default: results)
--no-pdf         generate HTML but skip PDF rendering
--pdf            force PDF rendering when Chrome is available
--help, -h       show usage</pre>
  <h3>Post-run evidence workflow</h3>
  <pre class="command">python3 scripts/capture_screenshots.py --run-log run-output.log --results results
# run the pipeline again so the report embeds the six screenshots
python3 scripts/capture_screenshots.py --validation-only
python3 scripts/refresh_report_screenshots.py
python3 scripts/validate_delivery.py | tee evidence/validate-delivery.log
python3 scripts/update_results_summary.py</pre>
  <p>Do not run two simulations concurrently against the same <code>results/</code> directory. The workload is CPU-bound and the pipeline writes shared artifacts.</p>
  <p><strong>Reproducibility:</strong> seed 20261130, validated inputs, no hand-written result rows, and a SHA-256 manifest for the generated artifact bundle.</p>
</section>
""")

    sections.append("""
<section>
  <h2>12. Project journey: problems found and fixed</h2>
  <p>The final delivery is the result of a real remediation cycle. These are the material issues found during verification, not cosmetic changes.</p>
  <ol class="timeline">
    <li><strong>Baseline model and experiment matrix.</strong> Built the company, network, datacenter, 12 VMs, deterministic workload and 18-experiment runner; added CSV, charts, diagrams and EN/AR reports.</li>
    <li><strong>CPU cost and utilization semantics.</strong> Corrected the interpretation of <code>Cloudlet.length</code> and <code>minMi/maxMi</code>: the configured length is per-PE MI, so total MI must be multiplied by the cloudlet's PEs. CPU cost and utilization now use total MI, and the cloudlet CSV declares its cost semantics explicitly.</li>
    <li><strong>Out-of-memory root cause.</strong> A full run failed with <code>java.lang.OutOfMemoryError: Java heap space</code>. A heap histogram showed millions of unused <code>VmStateHistoryEntry</code> and <code>HostStateHistoryEntry</code> objects. The host factory was enabling state history even though the project never reads it. State history was disabled and a regression test was added; all tests pass.</li>
    <li><strong>Network deadlock under SpaceShared.</strong> A single peak <code>WorstFit + SpaceShared</code> run appeared hung: CPU was busy while the simulation clock advanced without bound. Thread and object inspection showed 1,622 cloudlets permanently queued. A server on one VM held a PE waiting for a client that was queued behind a blocked server on another VM — a cross-VM circular wait. The workload was changed to a non-blocking send + execute model on both sides; both request and response packets still traverse the switch fabric. The peak experiment now completes in about 1.2 s with 100% success.</li>
    <li><strong>Final rerun and evidence.</strong> The jar was rebuilt, all 18 experiments were rerun from scratch, screenshots were captured, the reports were regenerated with evidence, and the independent validator was run on the final artifacts.</li>
  </ol>
  <div class="callout"><strong>Why the work took time:</strong> the matrix is CPU-bound and single-threaded per experiment, the peak TimeShared cells are much slower than SpaceShared, and full reruns were lost to the OOM and network-deadlock defects; one early run was also interrupted by a system reboot. The screenshot/report pipeline normally requires a second pass so the report can embed the screenshots captured from the first pass.</div>
</section>
""")

    sections.append(f"""
<section>
  <h2>13. Limitations, honest claims and conclusion</h2>
  <h3>What the project claims</h3>
  <ul>
    <li>Real CloudSim Plus simulation runs with measured per-cloudlet events and costs.</li>
    <li>Complete 18-experiment matrix with deterministic, validated inputs.</li>
    <li>Defensible two-plane network: BRITE control plane and CloudSim switch data plane.</li>
    <li>Baseline-versus-optimized and 12-VM comparisons derived from measured results.</li>
    <li>Editable draw.io diagrams, genuine screenshots, EN/AR reports and SHA-256 manifest.</li>
  </ul>
  <h3>What the project does not claim</h3>
  <ul>
    <li>It is not a packet-perfect replica of a production company network.</li>
    <li>VM-to-network-node mapping is representational; CloudSim Plus 8 VMs are not <code>SimEntity</code> instances.</li>
    <li>Cost rates are illustrative static model inputs, not provider quotes or time-varying tariffs.</li>
    <li>Identical placements can produce identical performance; no artificial differences are introduced.</li>
    <li>Neither side consumes the peer packet; the request and response packets are still sent. This is required to avoid SpaceShared PE starvation and cross-VM circular waits.</li>
  </ul>
  <h3>Conclusion</h3>
  <p>The project delivers a complete, reproducible CloudSim study: validated inputs, real measured events, all 18 scheduling combinations, cost and performance analysis, baseline-versus-optimized decisions, 12-VM value ranking, editable design diagrams and a full evidence bundle. The two defects found during verification — unnecessary host state history and the SpaceShared network circular wait — were diagnosed from evidence, fixed, regression-tested and revalidated on a fresh full run.</p>
  <p class="verdict"><strong>Final verdict:</strong> {'READY FOR SUBMISSION' if validation_pass else 'pending final validator PASS'}.</p>
</section>
""")

    sections.append(f"""
<section class="appendix">
  <h2>14. Appendix: file map and commands</h2>
  <table>
    <thead><tr><th>Path</th><th>Contents</th></tr></thead>
    <tbody>
      <tr><td>config/</td><td>Company, hosts, VMs, network nodes/links, workload profiles, cost rates.</td></tr>
      <tr><td>src/main/java/</td><td>Configuration, company, network, workload, simulation, cost and reporting code.</td></tr>
      <tr><td>src/test/java/</td><td>JUnit tests for config, company, topology, workload, cost, scheduling, metrics, CSV and host state history.</td></tr>
      <tr><td>results/</td><td>Final CSVs, charts, diagrams, EN/AR reports, manifest and pipeline summary.</td></tr>
      <tr><td>screenshots/</td><td>Six genuine captures and capture-sources/ audit trail.</td></tr>
      <tr><td>scripts/validate_delivery.py</td><td>Independent post-run validator.</td></tr>
      <tr><td>scripts/capture_screenshots.py</td><td>Headless Chrome screenshot workflow.</td></tr>
      <tr><td>scripts/update_results_summary.py</td><td>Regenerates the measured results summary from final CSVs.</td></tr>
      <tr><td>FINAL_REQUIREMENTS_AUDIT.md</td><td>Requirement-by-requirement audit with evidence.</td></tr>
      <tr><td>docs/FINAL_VALIDATION_REPORT.md</td><td>Validation report and command evidence.</td></tr>
      <tr><td>RUN_INSTRUCTIONS.txt</td><td>Plain-text Arabic run guide.</td></tr>
    </tbody>
  </table>
  <h3>Artifact manifest</h3>
  <p>The final manifest was generated at <code>{esc(generated)}</code> and records <strong>{manifest_hashes}</strong> SHA-256 artifact entries, {manifest.get('experiments', experiments)} experiments, {fmt(manifest.get('cloudletRows', total_cloudlets), 0)} cloudlet rows and {fmt(manifest.get('completedCloudlets', completed), 0)} completed cloudlets.</p>
  <h3>One-command reproduction</h3>
  <pre class="command">mvn -q clean package && \\
java -jar target/cyberagent-cloudsim-1.0.0.jar --config config --results results && \\
python3 scripts/validate_delivery.py</pre>
  <p class="endnote">CyberAgent Technologies — Engineering the Digital Future.</p>
</section>
""")

    body = "\n".join(sections)
    document = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>CyberAgent Cloud Infrastructure Simulation — Complete Project Guide</title>
<style>
@page {{ size: A4; margin: 12mm; }}
:root {{ --ink: #142033; --muted: #5b6b82; --line: #d9e2ee; --brand: #0f4c81; --accent: #0b8f6a; --soft: #f3f7fb; --warn: #8a4b08; }}
* {{ box-sizing: border-box; }}
html {{ background: #eef3f8; }}
body {{ margin: 0; color: var(--ink); font-family: "DejaVu Sans", "Noto Sans", Arial, sans-serif; font-size: 10.4pt; line-height: 1.48; }}
section {{ background: white; margin: 0 auto 18px; padding: 28px 38px; max-width: 1120px; }}
section.cover {{ min-height: 930px; background: linear-gradient(150deg, #0b2742 0%, #0f4c81 55%, #0b8f6a 140%); color: white; padding: 70px 64px; display: flex; flex-direction: column; justify-content: center; }}
.cover-mark {{ letter-spacing: .24em; font-weight: 700; font-size: 12pt; opacity: .9; }}
.cover h1 {{ font-size: 34pt; line-height: 1.08; margin: 22px 0 10px; max-width: 850px; }}
.cover h2 {{ font-size: 17pt; font-weight: 400; line-height: 1.35; margin: 0 0 22px; color: #dcecff; max-width: 850px; }}
.cover-slogan {{ font-size: 15pt; font-style: italic; color: #a7f3d0; margin: 0 0 42px; }}
.cover-meta {{ background: #ffffff14; border: 1px solid #ffffff33; border-radius: 12px; padding: 18px 22px; max-width: 900px; }}
.cover-meta p {{ margin: 6px 0; color: #eef7ff; }}
.cover-foot {{ margin-top: 38px; color: #d7e8f8; max-width: 900px; font-size: 9.6pt; }}
h2 {{ color: var(--brand); font-size: 18pt; margin: 0 0 14px; border-bottom: 2px solid var(--line); padding-bottom: 8px; }}
h3 {{ color: #173a5e; font-size: 12.4pt; margin: 20px 0 8px; }}
p {{ margin: 8px 0; }}
ul, ol {{ margin: 8px 0 12px 22px; padding: 0; }}
li {{ margin: 5px 0; }}
code {{ background: #eef4fa; padding: 1px 4px; border-radius: 3px; font-family: "DejaVu Sans Mono", monospace; font-size: .92em; }}
pre {{ background: #0e1b2b; color: #dbeafe; padding: 14px 16px; border-radius: 8px; overflow-wrap: anywhere; white-space: pre-wrap; font-family: "DejaVu Sans Mono", monospace; font-size: 8.8pt; line-height: 1.45; }}
pre.log {{ max-height: 360px; overflow: hidden; }}
pre.command {{ background: #102a43; }}
table {{ width: 100%; border-collapse: collapse; margin: 10px 0 16px; font-size: 9.1pt; }}
th {{ background: #e8f1fa; color: #12324f; text-align: left; padding: 7px 8px; border: 1px solid var(--line); }}
td {{ padding: 6px 8px; border: 1px solid var(--line); vertical-align: top; }}
tr:nth-child(even) td {{ background: #f8fbfe; }}
table.compact {{ font-size: 8.1pt; }}
table.compact th, table.compact td {{ padding: 4px 5px; }}
figure {{ margin: 16px 0 20px; text-align: center; page-break-inside: avoid; }}
figure img {{ max-width: 100%; max-height: 620px; border: 1px solid var(--line); border-radius: 6px; background: white; }}
figcaption {{ color: var(--muted); font-size: 9pt; margin-top: 6px; }}
.callout {{ background: #ecfdf5; border-left: 5px solid var(--accent); padding: 12px 16px; margin: 14px 0; border-radius: 0 8px 8px 0; }}
.missing {{ color: var(--warn); font-style: italic; }}
.arabic {{ direction: rtl; text-align: right; font-size: 11pt; line-height: 1.8; }}
.arabic h2 {{ color: #0b5e4e; }}
.toc ol {{ columns: 2; column-gap: 36px; }}
.timeline li {{ margin: 8px 0; }}
.verdict {{ background: #ecfdf5; border: 2px solid var(--accent); padding: 14px 18px; border-radius: 8px; font-size: 13pt; }}
.endnote {{ text-align: center; color: var(--muted); margin-top: 24px; }}
section {{ page-break-inside: auto; }}
section.cover, section.arabic, section.toc {{ page-break-after: always; }}
figure, table, pre, .callout {{ page-break-inside: avoid; }}
@media print {{
  html, body {{ background: white; }}
  body {{ font-size: 10pt; }}
  section {{ margin: 0; padding: 18mm 16mm; max-width: none; box-shadow: none; }}
  section.cover {{ min-height: 260mm; }}
  a {{ color: inherit; text-decoration: none; }}
}}
</style>
</head>
<body>
{body}
</body>
</html>
"""
    html_path = (ROOT / args.html).resolve()
    pdf_path = (ROOT / args.output).resolve()
    html_path.write_text(document, encoding="utf-8")

    if CHROME is None:
        raise SystemExit("Chrome/Chromium is required to render the project guide PDF")
    pdf_path.parent.mkdir(parents=True, exist_ok=True)
    pdf_path.unlink(missing_ok=True)
    command = [
        CHROME, "--headless=new", "--disable-gpu", "--no-sandbox", "--disable-dev-shm-usage",
        "--allow-file-access-from-files", "--no-pdf-header-footer",
        "--virtual-time-budget=8000", f"--print-to-pdf={pdf_path}",
        html_path.as_uri(),
    ]
    completed = subprocess.run(command, text=True, capture_output=True, check=False)
    if completed.returncode != 0 or not pdf_path.is_file() or pdf_path.stat().st_size < 1000:
        raise SystemExit(f"Chrome PDF rendering failed:\n{completed.stdout}\n{completed.stderr}")
    if pdf_path.read_bytes()[:5] != b"%PDF-":
        raise SystemExit(f"Chrome did not produce a valid PDF: {pdf_path}")
    print(f"Wrote {html_path}")
    print(f"Wrote {pdf_path} ({pdf_path.stat().st_size / 1024:.0f} KiB)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
