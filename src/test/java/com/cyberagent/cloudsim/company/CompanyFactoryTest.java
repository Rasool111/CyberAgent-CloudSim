package com.cyberagent.cloudsim.company;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.ConfigLoader;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanyFactoryTest {
    @Test
    void buildsExactlyFiftyUniqueEmployeesAcrossNineUnits() {
        final AppConfig config = ConfigLoader.loadDefault();
        final Company company = CompanyFactory.create(config);

        assertEquals(50, company.totalEmployees());
        assertEquals(9, company.organizationalUnits().size());
        assertEquals(8, company.departmentCount());
        assertEquals(1, company.executiveOffice().employeeCount());
        assertEquals(50, company.employees().size());
        assertEquals(50, new HashSet<>(company.employees().stream().map(Employee::employeeCode).toList()).size());
        assertEquals(50, new HashSet<>(company.employees().stream().map(Employee::id).toList()).size());
        assertTrue(company.employees().stream().allMatch(e -> e.employeeCode().matches("EMP-\\d{3}")));
        assertTrue(company.employees().stream().allMatch(e -> !e.displayName().isBlank()));
        assertTrue(company.organizationalUnits().stream().allMatch(u -> u.employeeCount() == u.configuration().employeeCount()));
        assertEquals("Chief Executive Officer", company.executiveOffice().employees().get(0).role());
        assertFalse(company.departments().isEmpty());
        assertFalse(company.companyType().isBlank());
        assertFalse(company.businessModel().isBlank());
        assertTrue(company.teams().contains("8"));
        assertTrue(company.services().contains("API"));
    }

    @Test
    void keepsTheDeclaredHeadcountsPerUnit() {
        final Company company = CompanyFactory.create(ConfigLoader.loadDefault());
        final List<Integer> counts = company.organizationalUnits().stream()
                .map(OrganizationalUnit::employeeCount).toList();
        assertEquals(List.of(1, 14, 5, 5, 6, 4, 4, 6, 5), counts);
    }
}
