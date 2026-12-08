package com.certtracker.controller;

import com.certtracker.entity.Employee;
import com.certtracker.certtracker.repository.EmployeeRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employees")
@CrossOrigin(origins = "*")
public class EmployeeController {

    @Autowired
    private EmployeeRepository employeeRepository;

    // 1. Add new employee
    @PostMapping
    public Employee addEmployee(@RequestBody Employee employee) {

        employee.setStatus("ONBOARDING");

        return employeeRepository.save(employee);
    }

    // 2. Get all employees
    @GetMapping
    public List<Employee> getAllEmployees() {

        return employeeRepository.findAll();
    }

    // 3. Get employee by ID
    @GetMapping("/{id}")
    public Employee getEmployee(@PathVariable Long id) {

        return employeeRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Employee not found"));
    }

    // 4. Update employee details
    @PutMapping("/{id}")
    public Employee updateEmployee(
            @PathVariable Long id,
            @RequestBody Employee updatedEmployee) {

        Employee employee = employeeRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Employee not found"));

        employee.setEmployeeName(updatedEmployee.getEmployeeName());
        employee.setEmail(updatedEmployee.getEmail());
        employee.setDepartment(updatedEmployee.getDepartment());
        employee.setRole(updatedEmployee.getRole());
        employee.setJoiningDate(updatedEmployee.getJoiningDate());

        return employeeRepository.save(employee);
    }

    // 5. Update onboarding checklist
    @PutMapping("/{id}/onboarding-checklist")
    public Employee updateOnboardingChecklist(
            @PathVariable Long id,
            @RequestBody Employee updatedEmployee) {

        Employee employee = employeeRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Employee not found"));

        if ("OFFBOARDING".equals(employee.getStatus())
                || "OFFBOARDED".equals(employee.getStatus())) {
            throw new RuntimeException(
                    "Cannot update onboarding after offboarding started");
        }

        employee.setLaptopAssigned(updatedEmployee.isLaptopAssigned());
        employee.setCompanyEmailAssigned(updatedEmployee.isCompanyEmailAssigned());
        employee.setSoftwareAccessCompleted(updatedEmployee.isSoftwareAccessCompleted());
        employee.setNetworkAccessCompleted(updatedEmployee.isNetworkAccessCompleted());

        if (employee.isLaptopAssigned()
                && employee.isCompanyEmailAssigned()
                && employee.isSoftwareAccessCompleted()
                && employee.isNetworkAccessCompleted()) {

            employee.setStatus("ACTIVE");

        } else {
            employee.setStatus("ONBOARDING");
        }

        return employeeRepository.save(employee);
    }

    // 6. Start employee offboarding
    @PutMapping("/{id}/offboarding")
    public Employee startOffboarding(
            @PathVariable Long id,
            @RequestBody Employee updatedEmployee) {

        Employee employee = employeeRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Employee not found"));

        employee.setExitDate(updatedEmployee.getExitDate());
        employee.setStatus("OFFBOARDING");

        return employeeRepository.save(employee);
    }

    // 7. Update offboarding checklist
    @PutMapping("/{id}/offboarding-checklist")
    public Employee updateOffboardingChecklist(
            @PathVariable Long id,
            @RequestBody Employee updatedEmployee) {

        Employee employee = employeeRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Employee not found"));

        if (!"OFFBOARDING".equals(employee.getStatus())) {
            throw new RuntimeException(
                    "Please start offboarding first");
        }

        employee.setEmailDeactivated(updatedEmployee.isEmailDeactivated());
        employee.setApplicationAccessRemoved(updatedEmployee.isApplicationAccessRemoved());
        employee.setNetworkAccessRemoved(updatedEmployee.isNetworkAccessRemoved());
        employee.setDeviceReturned(updatedEmployee.isDeviceReturned());

        if (employee.isEmailDeactivated()
                && employee.isApplicationAccessRemoved()
                && employee.isNetworkAccessRemoved()
                && employee.isDeviceReturned()) {

            employee.setStatus("OFFBOARDED");

        } else {
            employee.setStatus("OFFBOARDING");
        }

        return employeeRepository.save(employee);
    }
}
