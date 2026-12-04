package com.datavvy.vms.service;

import com.datavvy.vms.dto.CreateMaintenanceRecordRequest;
import com.datavvy.vms.dto.MaintenanceRecordResponse;
import com.datavvy.vms.dto.PatchMaintenanceRecordRequest;

import java.util.List;

public interface MaintenanceRecordService {

    MaintenanceRecordResponse create(CreateMaintenanceRecordRequest request);

    List<MaintenanceRecordResponse> getAll(String status);

    MaintenanceRecordResponse update(Long id, PatchMaintenanceRecordRequest request);

    void delete(Long id);
}
