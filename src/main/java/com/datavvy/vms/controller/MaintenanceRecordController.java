package com.datavvy.vms.controller;

import com.datavvy.vms.dto.CreateMaintenanceRecordRequest;
import com.datavvy.vms.dto.MaintenanceRecordResponse;
import com.datavvy.vms.dto.PatchMaintenanceRecordRequest;
import com.datavvy.vms.service.MaintenanceRecordService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/maintenance")
public class MaintenanceRecordController {

    private final MaintenanceRecordService maintenanceRecordService;

    public MaintenanceRecordController(MaintenanceRecordService maintenanceRecordService) {
        this.maintenanceRecordService = maintenanceRecordService;
    }

    @PostMapping
    public ResponseEntity<MaintenanceRecordResponse> create(
            @Valid @RequestBody CreateMaintenanceRecordRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(maintenanceRecordService.create(request));
    }

    @GetMapping
    public ResponseEntity<List<MaintenanceRecordResponse>> getAll(
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(maintenanceRecordService.getAll(status));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<MaintenanceRecordResponse> update(
            @PathVariable Long id,
            @RequestBody PatchMaintenanceRecordRequest request
    ) {
        return ResponseEntity.ok(maintenanceRecordService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        maintenanceRecordService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
