package com.datavvy.vms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class CreateMaintenanceRecordRequest {

    @NotNull
    private Long vehicleId;

    @NotBlank
    private String serviceType;

    @NotBlank
    private String plan;

    @NotNull
    private LocalDate dueDate;

    @NotBlank
    private String workshop;

    private String notes;

    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }
    public String getPlan() { return plan; }
    public void setPlan(String plan) { this.plan = plan; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getWorkshop() { return workshop; }
    public void setWorkshop(String workshop) { this.workshop = workshop; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
