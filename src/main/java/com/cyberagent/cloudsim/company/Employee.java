package com.cyberagent.cloudsim.company;

/** A logical company user. Employees generate workload but do not map 1:1 to VMs. */
public record Employee(long id, String employeeCode, String displayName, String organizationalUnitId, String role) {
}
