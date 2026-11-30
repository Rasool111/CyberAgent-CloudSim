package com.cyberagent.cloudsim.simulation;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.cost.CostCalculator;
import com.cyberagent.cloudsim.datacenter.HostFactory;
import com.cyberagent.cloudsim.datacenter.VmCatalog;
import com.cyberagent.cloudsim.datacenter.VmFactory;
import com.cyberagent.cloudsim.metrics.ExperimentDefinition;
import com.cyberagent.cloudsim.metrics.ExperimentResult;
import com.cyberagent.cloudsim.metrics.MetricsCalculator;
import com.cyberagent.cloudsim.network.NetworkFabric;
import com.cyberagent.cloudsim.network.NetworkFabricFactory;
import com.cyberagent.cloudsim.network.NetworkRuntime;
import com.cyberagent.cloudsim.network.NetworkTopologyBuilder;
import com.cyberagent.cloudsim.network.NetworkTopologyModel;
import com.cyberagent.cloudsim.scheduling.VmAllocationPolicyFactory;
import com.cyberagent.cloudsim.workloads.WorkloadScenario;
import com.cyberagent.cloudsim.workloads.WorkloadSpec;
import org.cloudsimplus.brokers.DatacenterBrokerSimple;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.cloudlets.CloudletSimple;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.network.NetworkDatacenter;
import org.cloudsimplus.hosts.network.NetworkHost;
import org.cloudsimplus.vms.network.NetworkVm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Runs exactly one experiment with a fresh CloudSim simulation. */
public final class SimulationRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(SimulationRunner.class);
    private final AppConfig config;
    private final NetworkTopologyModel topologyModel;
    private final MetricsCalculator metricsCalculator;

    public SimulationRunner(final AppConfig config) {
        this.config = config;
        this.topologyModel = new NetworkTopologyModel(config);
        this.metricsCalculator = new MetricsCalculator(new CostCalculator(config.costRates()));
    }

    public ExperimentResult run(final ExperimentDefinition definition, final WorkloadScenario scenario) {
        LOGGER.info("Running {} ({} cloudlets)", definition.experimentId(), scenario.requests().size());
        final CloudSimPlus simulation = new CloudSimPlus();

        final List<NetworkHost> hosts = HostFactory.create(config.host());
        final List<NetworkVm> vms = VmFactory.create(config.vms(), definition.schedulingPolicy());
        final VmCatalog catalog = new VmCatalog(vms, config.vms());

        final NetworkDatacenter datacenter = new NetworkDatacenter(
                simulation,
                hosts,
                VmAllocationPolicyFactory.create(definition.allocationPolicy()));
        datacenter.setSchedulingInterval(1.0);
        datacenter.getCharacteristics()
                .setCostPerSecond(config.costRates().vmPlatformPerSecond())
                .setCostPerMem(config.costRates().memoryPerMbSecond())
                .setCostPerStorage(config.costRates().storagePerGbHour())
                .setCostPerBw(config.costRates().bandwidthPerMb());

        final DatacenterBrokerSimple broker = new DatacenterBrokerSimple(simulation, "CyberAgentBroker-" + definition.experimentId());
        broker.setShutdownWhenIdle(true);

        final NetworkFabric fabric = NetworkFabricFactory.create(simulation, datacenter, hosts);
        final NetworkRuntime network = NetworkTopologyBuilder.build(
                simulation, datacenter, broker, fabric, vms, topologyModel);

        final Map<Integer, Long> hostByVm = new HashMap<>();
        for (NetworkVm vm : vms) {
            vm.addOnHostAllocationListener(info -> hostByVm.put((int) vm.getId(), info.getHost().getId()));
        }

        broker.submitVmList(vms);

        final List<Cloudlet> cloudlets = new ArrayList<>(scenario.requests().size());
        for (WorkloadSpec spec : scenario.requests()) {
            final Cloudlet cloudlet = new CloudletSimple(spec.id(), spec.lengthMi(), spec.pes())
                    .setFileSize(spec.inputMb())
                    .setOutputSize(spec.outputMb());
            final NetworkVm vm = catalog.nextForRole(spec.targetRole());
            broker.bindCloudletToVm(cloudlet, vm);
            cloudlets.add(cloudlet);
        }
        broker.submitCloudletList(cloudlets);

        simulation.start();

        // VM destruction may happen during broker shutdown; retain the
        // placement snapshot captured at host-allocation time.
        for (NetworkVm vm : vms) {
            if (vm.getHost() != null) {
                hostByVm.putIfAbsent((int) vm.getId(), vm.getHost().getId());
            }
        }

        final ExperimentResult result = metricsCalculator.calculate(
                definition,
                scenario,
                cloudlets,
                vms,
                catalog,
                config.host(),
                network.brokerToDatacenterDelayMs(),
                hostByVm);

        LOGGER.info("Finished {}: makespan={} s, success={}%, cost={} USD",
                definition.experimentId(),
                "%.3f".formatted(result.metrics().makespanSeconds()),
                "%.2f".formatted(result.metrics().successRatePercent()),
                "%.6f".formatted(result.metrics().totalCostUsd()));
        return result;
    }
}
