package com.datavvy.vms.dto;

import com.datavvy.vms.entity.MaintenanceStatus;

import java.time.LocalDate;

public class PatchMaintenanceRecordRequest {

    private Long vehicleId;
    private String serviceType;
    private String plan;
    private LocalDate dueDate;
    private String workshop;
    private String notes;
    private MaintenanceStatus status;

    public boolean hasChanges() {
        return vehicleId != null
                || serviceType != null
                || plan != null
                || dueDate != null
                || workshop != null
                || notes != null
                || status != null;
    }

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
    public MaintenanceStatus getStatus() { return status; }
    public void setStatus(MaintenanceStatus status) { this.status = status; }
}
