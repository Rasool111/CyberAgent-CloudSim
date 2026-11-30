package com.cyberagent.cloudsim.config;

/**
 * An organizational unit. The assignment's table contains nine named units
 * that total 50 employees while separately requiring exactly eight departments.
 * The Executive Management unit is therefore modelled as a governance office,
 * leaving eight delivery departments and preserving all supplied headcounts.
 */
public record DepartmentConfig(
        String id,
        String name,
        String unitType,
        int employeeCount,
        String responsibilities,
        String servicesUsed,
        String workloadProfile) {

    public boolean isDepartment() {
        return "DEPARTMENT".equalsIgnoreCase(unitType);
    }

    public boolean isExecutiveOffice() {
        return "EXECUTIVE_OFFICE".equalsIgnoreCase(unitType);
    }
}
