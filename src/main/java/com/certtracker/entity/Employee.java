package com.certtracker.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "employees")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String employeeId;
    private String employeeName;
    private String email;
    private String department;

    @Column(name = "employee_role")
    private String role;

    private LocalDate joiningDate;
    private LocalDate exitDate;

    private String status;

    private boolean laptopAssigned;
    private boolean companyEmailAssigned;
    private boolean softwareAccessCompleted;
    private boolean networkAccessCompleted;

    private boolean emailDeactivated;
    private boolean applicationAccessRemoved;
    private boolean networkAccessRemoved;
    private boolean deviceReturned;

    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(String employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public LocalDate getJoiningDate() {
        return joiningDate;
    }

    public void setJoiningDate(LocalDate joiningDate) {
        this.joiningDate = joiningDate;
    }

    public LocalDate getExitDate() {
        return exitDate;
    }

    public void setExitDate(LocalDate exitDate) {
        this.exitDate = exitDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isLaptopAssigned() {
        return laptopAssigned;
    }

    public void setLaptopAssigned(boolean laptopAssigned) {
        this.laptopAssigned = laptopAssigned;
    }

    public boolean isCompanyEmailAssigned() {
        return companyEmailAssigned;
    }

    public void setCompanyEmailAssigned(boolean companyEmailAssigned) {
        this.companyEmailAssigned = companyEmailAssigned;
    }

    public boolean isSoftwareAccessCompleted() {
        return softwareAccessCompleted;
    }

    public void setSoftwareAccessCompleted(boolean softwareAccessCompleted) {
        this.softwareAccessCompleted = softwareAccessCompleted;
    }

    public boolean isNetworkAccessCompleted() {
        return networkAccessCompleted;
    }

    public void setNetworkAccessCompleted(boolean networkAccessCompleted) {
        this.networkAccessCompleted = networkAccessCompleted;
    }

    public boolean isEmailDeactivated() {
        return emailDeactivated;
    }

    public void setEmailDeactivated(boolean emailDeactivated) {
        this.emailDeactivated = emailDeactivated;
    }

    public boolean isApplicationAccessRemoved() {
        return applicationAccessRemoved;
    }

    public void setApplicationAccessRemoved(boolean applicationAccessRemoved) {
        this.applicationAccessRemoved = applicationAccessRemoved;
    }

    public boolean isNetworkAccessRemoved() {
        return networkAccessRemoved;
    }

    public void setNetworkAccessRemoved(boolean networkAccessRemoved) {
        this.networkAccessRemoved = networkAccessRemoved;
    }

    public boolean isDeviceReturned() {
        return deviceReturned;
    }

    public void setDeviceReturned(boolean deviceReturned) {
        this.deviceReturned = deviceReturned;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
