package com.datavvy.vms.dto;

import com.datavvy.vms.entity.MaintenanceRecord;
import com.datavvy.vms.entity.MaintenanceStatus;

import java.time.LocalDate;

public class MaintenanceRecordResponse {

    private Long id;
    private Long vehicleId;
    private String vehicleName;
    private String vehiclePlate;
    private String vehicleType;
    private String serviceType;
    private String plan;
    private LocalDate dueDate;
    private String workshop;
    private String notes;
    private MaintenanceStatus status;

    public static MaintenanceRecordResponse fromEntity(MaintenanceRecord record) {
        MaintenanceRecordResponse response = new MaintenanceRecordResponse();
        response.id = record.getId();
        response.vehicleId = record.getVehicleId();
        response.vehicleName = record.getVehicleName();
        response.vehiclePlate = record.getVehiclePlate();
        response.vehicleType = record.getVehicleType();
        response.serviceType = record.getServiceType();
        response.plan = record.getPlan();
        response.dueDate = record.getDueDate();
        response.workshop = record.getWorkshop();
        response.notes = record.getNotes();
        response.status = record.getStatus();
        return response;
    }

    public Long getId() { return id; }
    public Long getVehicleId() { return vehicleId; }
    public String getVehicleName() { return vehicleName; }
    public String getVehiclePlate() { return vehiclePlate; }
    public String getVehicleType() { return vehicleType; }
    public String getServiceType() { return serviceType; }
    public String getPlan() { return plan; }
    public LocalDate getDueDate() { return dueDate; }
    public String getWorkshop() { return workshop; }
    public String getNotes() { return notes; }
    public MaintenanceStatus getStatus() { return status; }
}
