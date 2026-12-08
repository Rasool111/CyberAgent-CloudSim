package com.cyberagent.cloudsim.company;

import java.util.List;

public record Company(
        String name,
        String shortName,
        String industry,
        String companyType,
        String businessModel,
        String teams,
        String services,
        String slogan,
        List<OrganizationalUnit> organizationalUnits) {

    public int totalEmployees() {
        return organizationalUnits.stream().mapToInt(OrganizationalUnit::employeeCount).sum();
    }

    public List<OrganizationalUnit> departments() {
        return organizationalUnits.stream().filter(OrganizationalUnit::isDepartment).toList();
    }

    public OrganizationalUnit executiveOffice() {
        return organizationalUnits.stream()
                .filter(unit -> !unit.isDepartment())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Executive office is missing"));
    }

    public int departmentCount() {
        return departments().size();
    }

    public List<Employee> employees() {
        return organizationalUnits.stream().flatMap(unit -> unit.employees().stream()).toList();
    }
}
