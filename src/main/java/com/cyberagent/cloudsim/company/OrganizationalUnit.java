package com.cyberagent.cloudsim.company;

import com.cyberagent.cloudsim.config.DepartmentConfig;

import java.util.List;

public record OrganizationalUnit(DepartmentConfig configuration, List<Employee> employees) {
    public int employeeCount() {
        return employees.size();
    }

    public String id() {
        return configuration.id();
    }

    public String name() {
        return configuration.name();
    }

    public boolean isDepartment() {
        return configuration.isDepartment();
    }
}
