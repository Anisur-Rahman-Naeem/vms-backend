package com.datavvy.vms.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class CreateDriverRequest {

    @NotBlank(message = "Full name is required")
    @Size(max = 150, message = "Full name must not exceed 150 characters")
    private String fullName;

    @NotBlank(message = "License number is required")
    @Size(max = 80, message = "License number must not exceed 80 characters")
    private String licenseNumber;

    @NotBlank(message = "License class is required")
    @Size(max = 30, message = "License class must not exceed 30 characters")
    private String licenseClass;

    @NotNull(message = "License expiry date is required")
    @FutureOrPresent(message = "License expiry date must not be in the past")
    private LocalDate licenseExpiryDate;

    @NotBlank(message = "Phone is required")
    @Size(max = 40, message = "Phone must not exceed 40 characters")
    private String phone;

    @Email(message = "Email must be a valid email address")
    @Size(max = 254, message = "Email must not exceed 254 characters")
    private String email;

    @Size(max = 100, message = "Department must not exceed 100 characters")
    private String department;

    @NotBlank(message = "Status is required")
    @Pattern(regexp = "ACTIVE|INACTIVE|SUSPENDED", flags = Pattern.Flag.CASE_INSENSITIVE,
            message = "Status must be ACTIVE, INACTIVE, or SUSPENDED")
    private String status;

    @Positive(message = "Assigned vehicle ID must be positive")
    private Long assignedVehicleId;

    @Size(max = 100, message = "Assigned vehicle plate must not exceed 100 characters")
    private String assignedVehiclePlate;

    @Size(max = 150, message = "Assigned vehicle name must not exceed 150 characters")
    private String assignedVehicleName;

    @Min(value = 0, message = "Years of experience cannot be negative")
    private Integer yearsExperience;

    @Size(max = 2000, message = "Notes must not exceed 2000 characters")
    private String notes;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String licenseNumber) { this.licenseNumber = licenseNumber; }

    public String getLicenseClass() { return licenseClass; }
    public void setLicenseClass(String licenseClass) { this.licenseClass = licenseClass; }

    public LocalDate getLicenseExpiryDate() { return licenseExpiryDate; }
    public void setLicenseExpiryDate(LocalDate licenseExpiryDate) { this.licenseExpiryDate = licenseExpiryDate; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getAssignedVehicleId() { return assignedVehicleId; }
    public void setAssignedVehicleId(Long assignedVehicleId) { this.assignedVehicleId = assignedVehicleId; }

    public String getAssignedVehiclePlate() { return assignedVehiclePlate; }
    public void setAssignedVehiclePlate(String assignedVehiclePlate) { this.assignedVehiclePlate = assignedVehiclePlate; }

    public String getAssignedVehicleName() { return assignedVehicleName; }
    public void setAssignedVehicleName(String assignedVehicleName) { this.assignedVehicleName = assignedVehicleName; }

    public Integer getYearsExperience() { return yearsExperience; }
    public void setYearsExperience(Integer yearsExperience) { this.yearsExperience = yearsExperience; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
