package com.cyberagent.cloudsim.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigLoaderTest {
    @Test
    void loadsTheMandatoryCompanyNetworkAndInfrastructureValues() {
        final AppConfig config = ConfigLoader.load(Path.of("config"));

        assertEquals("CyberAgent Technologies", config.companyName());
        assertEquals("Engineering the Digital Future.", config.slogan());
        assertEquals(50, config.declaredEmployees());
        assertEquals(8, config.declaredDepartments());
        assertEquals(50, config.totalEmployees());
        assertEquals(9, config.organizationalUnits().size());
        assertEquals(8, config.departmentCount());
        assertEquals(1, config.organizationalUnits().stream().filter(DepartmentConfig::isExecutiveOffice).count());

        assertEquals(4, config.host().count());
        assertEquals(32, config.host().pes());
        assertEquals(10_000, config.host().mipsPerPe());
        assertEquals(128L * 1024, config.host().ramMb());
        assertEquals(4L * 1024 * 1024, config.host().storageMb());
        assertEquals(10_000, config.host().bwMbps());

        assertEquals(12, config.vms().size());
        assertEquals(72, config.totalVCpus());
        assertEquals(184L * 1024, config.totalVmRamMb());
        assertEquals(14, config.networkNodes().size());
        assertEquals(14, config.networkLinks().size());
        assertEquals(23, config.workloadProfiles().size());

        assertEquals(1_000, config.scenario("normal").cloudletCount());
        assertEquals(3_000, config.scenario("high").cloudletCount());
        assertEquals(5_000, config.scenario("peak").cloudletCount());
        assertEquals(50, config.scenario("normal").activeUsers());
        assertEquals(150, config.scenario("high").activeUsers());
        assertEquals(250, config.scenario("peak").activeUsers());

        assertTrue(config.seed() > 0);
        assertTrue(config.costRates().cpuPerMi() > 0);
        assertTrue(config.costRates().memoryPerMbSecond() > 0);
        assertTrue(config.costRates().storagePerGbHour() > 0);
        assertTrue(config.costRates().bandwidthPerMb() > 0);
        assertTrue(config.costRates().vmPlatformPerSecond() > 0);
        assertEquals("USD", config.currency());
        assertFalse(config.industry().isBlank());
        assertTrue(config.companyType().contains("Cloud-native"));
        assertTrue(config.businessModel().contains("SaaS"));
        assertTrue(config.teams().contains("8"));
        assertTrue(config.services().contains("API"));
    }

    @Test
    void reportsMissingConfigurationDirectoryClearly() {
        assertThrows(ConfigException.class, () -> ConfigLoader.load(Path.of("does-not-exist")));
    }
}
