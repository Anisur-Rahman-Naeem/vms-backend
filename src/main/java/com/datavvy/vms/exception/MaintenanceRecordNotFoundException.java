package com.datavvy.vms.exception;

public class MaintenanceRecordNotFoundException extends RuntimeException {

    public MaintenanceRecordNotFoundException(Long id) {
        super("Maintenance record not found with id: " + id);
    }
}
