package com.datavvy.vms.dto;

import com.datavvy.vms.entity.Driver;
import com.datavvy.vms.entity.DriverDocument;
import com.datavvy.vms.entity.Vehicle;

import java.time.LocalDate;
import java.util.List;

public class DriverResponse {

    private Long id;
    private String fullName;
    private String licenseNumber;
    private String licenseClass;
    private LocalDate licenseExpiryDate;
    private String phone;
    private String email;
    private String department;
    private String status;
    private Long assignedVehicleId;
    private String assignedVehiclePlate;
    private String assignedVehicleName;
    private Integer yearsExperience;
    private String notes;
    private List<DriverDocumentResponse> documents;

    public static DriverResponse fromEntity(Driver driver, List<DriverDocument> documents) {
        DriverResponse response = new DriverResponse();
        response.id = driver.getId();
        response.fullName = driver.getFullName();
        response.licenseNumber = driver.getLicenseNumber();
        response.licenseClass = driver.getLicenseClass();
        response.licenseExpiryDate = driver.getLicenseExpiryDate();
        response.phone = driver.getPhone();
        response.email = driver.getEmail();
        response.department = driver.getDepartment();
        response.status = driver.getStatus();
        response.yearsExperience = driver.getYearsExperience();
        response.notes = driver.getNotes();

        Vehicle vehicle = driver.getAssignedVehicle();
        if (vehicle != null) {
            response.assignedVehicleId = vehicle.getId();
            response.assignedVehiclePlate = vehicle.getVehicleNumber();
            response.assignedVehicleName = (vehicle.getBrand() + " " + vehicle.getModel()).trim();
        }

        response.documents = documents.stream()
                .map(document -> DriverDocumentResponse.fromEntity(document, driver.getId()))
                .toList();
        return response;
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getLicenseNumber() { return licenseNumber; }
    public String getLicenseClass() { return licenseClass; }
    public LocalDate getLicenseExpiryDate() { return licenseExpiryDate; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getDepartment() { return department; }
    public String getStatus() { return status; }
    public Long getAssignedVehicleId() { return assignedVehicleId; }
    public String getAssignedVehiclePlate() { return assignedVehiclePlate; }
    public String getAssignedVehicleName() { return assignedVehicleName; }
    public Integer getYearsExperience() { return yearsExperience; }
    public String getNotes() { return notes; }
    public List<DriverDocumentResponse> getDocuments() { return documents; }
}
