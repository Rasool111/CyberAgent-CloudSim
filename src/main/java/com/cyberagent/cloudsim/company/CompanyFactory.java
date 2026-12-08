package com.cyberagent.cloudsim.company;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.DepartmentConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CompanyFactory {
    private CompanyFactory() {
    }

    public static Company create(final AppConfig config) {
        final List<OrganizationalUnit> units = new ArrayList<>();
        long employeeId = 1;
        for (DepartmentConfig unit : config.organizationalUnits()) {
            final List<Employee> employees = new ArrayList<>();
            for (int i = 0; i < unit.employeeCount(); i++) {
                final String code = "EMP-%03d".formatted(employeeId);
                final String role = unit.isExecutiveOffice()
                        ? "Chief Executive Officer"
                        : unit.name() + " Team Member";
                employees.add(new Employee(
                        employeeId,
                        code,
                        "CyberAgent " + code.toLowerCase(Locale.ROOT),
                        unit.id(),
                        role));
                employeeId++;
            }
            units.add(new OrganizationalUnit(unit, List.copyOf(employees)));
        }
        return new Company(
                config.companyName(),
                config.companyShortName(),
                config.industry(),
                config.companyType(),
                config.businessModel(),
                config.teams(),
                config.services(),
                config.slogan(),
                List.copyOf(units));
    }
}
