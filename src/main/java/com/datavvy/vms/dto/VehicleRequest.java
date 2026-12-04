package com.datavvy.vms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class VehicleRequest {

    @NotBlank(message = "Vehicle number is required")
    @Size(max = 50, message = "Vehicle number must not exceed 50 characters")
    private String vehicleNumber;

    @Size(max = 100, message = "Company name must not exceed 100 characters")
    private String company;

    @NotBlank(message = "Type is required")
    @Pattern(regexp = "(?i)SEDAN|SUV|TRUCK|VAN|ELECTRIC[_ -]?TRUCK",
            message = "Type must be SEDAN, SUV, TRUCK, VAN, or ELECTRIC_TRUCK")
    @Size(max = 50, message = "Type must not exceed 50 characters")
    private String type;

    @NotBlank(message = "Brand is required")
    @Size(max = 50, message = "Brand must not exceed 50 characters")
    private String brand;

    @NotBlank(message = "Model is required")
    @Size(max = 50, message = "Model must not exceed 50 characters")
    private String model;

    @NotBlank(message = "Status is required")
    @Pattern(regexp = "(?i)ACTIVE|MAINTENANCE|IN[_ -]?TRANSIT|RETIRED|INACTIVE",
            message = "Status must be ACTIVE, MAINTENANCE, IN_TRANSIT, or RETIRED")
    @Size(max = 30, message = "Status must not exceed 30 characters")
    private String status;

    @NotBlank(message = "VIN is required")
    @Size(min = 8, max = 50, message = "VIN must be between 8 and 50 characters")
    private String vin;

    @NotNull(message = "Year is required")
    @Min(value = 1980, message = "Year must be between 1980 and 2035")
    @Max(value = 2035, message = "Year must be between 1980 and 2035")
    private Integer year;

    @NotBlank(message = "Fuel type is required")
    @Pattern(regexp = "(?i)PETROL|DIESEL|ELECTRIC|HYBRID",
            message = "Fuel type must be PETROL, DIESEL, ELECTRIC, or HYBRID")
    @Size(max = 30, message = "Fuel type must not exceed 30 characters")
    private String fuelType;

    @NotNull(message = "Mileage is required")
    @Min(value = 0, message = "Mileage cannot be negative")
    private Integer mileage;

    @Size(max = 100, message = "Assigned driver must not exceed 100 characters")
    private String assignedDriver;

    private Long assignedDriverId;

    @Size(max = 100, message = "Department must not exceed 100 characters")
    private String department;

    @NotNull(message = "Last service date is required")
    private LocalDate lastServiceDate;

    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;

    public VehicleRequest() {}

    public VehicleRequest(String vehicleNumber, String company, String type, String brand, String model, String status) {
        this.vehicleNumber = vehicleNumber;
        this.company = company;
        this.type = type;
        this.brand = brand;
        this.model = model;
        this.status = status;
    }

    // Getters and setters

    public String getVehicleNumber() { return vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = vehicleNumber; }

    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getVin() { return vin; }
    public void setVin(String vin) { this.vin = vin; }

    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }

    public String getFuelType() { return fuelType; }
    public void setFuelType(String fuelType) { this.fuelType = fuelType; }

    public Integer getMileage() { return mileage; }
    public void setMileage(Integer mileage) { this.mileage = mileage; }

    public String getAssignedDriver() { return assignedDriver; }
    public void setAssignedDriver(String assignedDriver) { this.assignedDriver = assignedDriver; }

    public Long getAssignedDriverId() { return assignedDriverId; }
    public void setAssignedDriverId(Long assignedDriverId) { this.assignedDriverId = assignedDriverId; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public LocalDate getLastServiceDate() { return lastServiceDate; }
    public void setLastServiceDate(LocalDate lastServiceDate) { this.lastServiceDate = lastServiceDate; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
