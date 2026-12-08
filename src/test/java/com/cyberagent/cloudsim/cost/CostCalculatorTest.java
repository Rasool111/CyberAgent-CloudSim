package com.cyberagent.cloudsim.cost;

import com.cyberagent.cloudsim.config.CostRates;
import org.cloudsimplus.cloudlets.CloudletSimple;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CostCalculatorTest {
    private static final CostRates RATES = new CostRates(
            0.0000005, 0.0000000025, 0.00008, 0.000005, 0.00001);

    @Test
    void computesDirectCpuAndBandwidthForSinglePeCloudletRows() {
        final CloudletSimple cloudlet = new CloudletSimple(1, 1000, 1);
        cloudlet.setFileSize(10);
        cloudlet.setOutputSize(5);

        final double expected = 1000 * RATES.cpuPerMi() + 15 * RATES.bandwidthPerMb();
        assertEquals(expected, new CostCalculator(RATES).directCloudletCost(cloudlet), 1e-12);
    }

    @Test
    void computesDirectCpuFromTotalMiForMultiPeCloudletRows() {
        final CloudletSimple cloudlet = new CloudletSimple(2, 1000, 2);
        cloudlet.setFileSize(10);
        cloudlet.setOutputSize(5);

        final double expected = 2000 * RATES.cpuPerMi() + 15 * RATES.bandwidthPerMb();
        assertEquals(expected, new CostCalculator(RATES).directCloudletCost(cloudlet), 1e-12);
    }

    @Test
    void aggregatesVmCostsWithoutDroppingAComponent() {
        final CostBreakdown a = new CostBreakdown(1.0, 2.0, 3.0, 4.0, 5.0);
        final CostBreakdown b = new CostBreakdown(0.1, 0.2, 0.3, 0.4, 0.5);
        assertEquals(15.0, a.total(), 1e-12);
        assertEquals(16.5, a.plus(b).total(), 1e-12);
        assertEquals(16.5, new CostCalculator(RATES).aggregate(java.util.Map.of(
                1, new VmCost(1, "A", "ROLE", 0, 10, 1.0, 2.0, 3.0, 4.0, 5.0, 15.0),
                2, new VmCost(2, "B", "ROLE", 1, 5, 0.1, 0.2, 0.3, 0.4, 0.5, 1.5))).total(), 1e-12);
    }
}
