package com.datavvy.vms.service.impl;

import com.datavvy.vms.dto.CreateMaintenanceRecordRequest;
import com.datavvy.vms.dto.MaintenanceRecordResponse;
import com.datavvy.vms.dto.PatchMaintenanceRecordRequest;
import com.datavvy.vms.entity.MaintenanceRecord;
import com.datavvy.vms.entity.MaintenanceStatus;
import com.datavvy.vms.entity.Vehicle;
import com.datavvy.vms.exception.MaintenanceRecordNotFoundException;
import com.datavvy.vms.exception.VehicleNotFoundException;
import com.datavvy.vms.repository.MaintenanceRecordRepository;
import com.datavvy.vms.repository.VehicleRepository;
import com.datavvy.vms.service.MaintenanceRecordService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class MaintenanceRecordServiceImpl implements MaintenanceRecordService {

    private final MaintenanceRecordRepository maintenanceRecordRepository;
    private final VehicleRepository vehicleRepository;

    public MaintenanceRecordServiceImpl(
            MaintenanceRecordRepository maintenanceRecordRepository,
            VehicleRepository vehicleRepository
    ) {
        this.maintenanceRecordRepository = maintenanceRecordRepository;
        this.vehicleRepository = vehicleRepository;
    }

    @Override
    @Transactional
    public MaintenanceRecordResponse create(CreateMaintenanceRecordRequest request) {
        Vehicle vehicle = findVehicle(request.getVehicleId());
        MaintenanceRecord record = new MaintenanceRecord();
        applyVehicle(record, vehicle);
        record.setServiceType(request.getServiceType().trim());
        record.setPlan(request.getPlan().trim());
        record.setDueDate(request.getDueDate());
        record.setWorkshop(request.getWorkshop().trim());
        record.setNotes(normalizeNotes(request.getNotes()));
        record.setStatus(MaintenanceStatus.SCHEDULED);
        return MaintenanceRecordResponse.fromEntity(maintenanceRecordRepository.save(record));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaintenanceRecordResponse> getAll(String status) {
        List<MaintenanceRecord> records;
        if (status == null || status.isBlank()) {
            records = maintenanceRecordRepository.findAllByOrderByDueDateAsc();
        } else {
            Set<MaintenanceStatus> statuses = parseStatuses(status);
            records = maintenanceRecordRepository.findAllByStatusInOrderByDueDateAsc(statuses);
        }
        return records.stream().map(MaintenanceRecordResponse::fromEntity).toList();
    }

    @Override
    @Transactional
    public MaintenanceRecordResponse update(Long id, PatchMaintenanceRecordRequest request) {
        if (!request.hasChanges()) {
            throw new IllegalArgumentException("At least one maintenance field must be provided");
        }

        MaintenanceRecord record = findRecord(id);
        if (request.getVehicleId() != null) {
            applyVehicle(record, findVehicle(request.getVehicleId()));
        }
        if (request.getServiceType() != null) {
            record.setServiceType(requireText(request.getServiceType(), "serviceType"));
        }
        if (request.getPlan() != null) {
            record.setPlan(requireText(request.getPlan(), "plan"));
        }
        if (request.getDueDate() != null) {
            record.setDueDate(request.getDueDate());
        }
        if (request.getWorkshop() != null) {
            record.setWorkshop(requireText(request.getWorkshop(), "workshop"));
        }
        if (request.getNotes() != null) {
            record.setNotes(normalizeNotes(request.getNotes()));
        }
        if (request.getStatus() != null) {
            record.setStatus(request.getStatus());
        }
        return MaintenanceRecordResponse.fromEntity(maintenanceRecordRepository.save(record));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        maintenanceRecordRepository.delete(findRecord(id));
    }

    private MaintenanceRecord findRecord(Long id) {
        return maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new MaintenanceRecordNotFoundException(id));
    }

    private Vehicle findVehicle(Long id) {
        return vehicleRepository.findById(id).orElseThrow(() -> new VehicleNotFoundException(id));
    }

    private void applyVehicle(MaintenanceRecord record, Vehicle vehicle) {
        record.setVehicleId(vehicle.getId());
        record.setVehicleName(Stream.of(vehicle.getYear(), vehicle.getBrand(), vehicle.getModel())
                .filter(value -> value != null && !value.toString().isBlank())
                .map(Object::toString)
                .collect(Collectors.joining(" ")));
        record.setVehiclePlate(vehicle.getVehicleNumber());
        record.setVehicleType(vehicle.getType());
    }

    private String requireText(String value, String fieldName) {
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return normalized;
    }

    private String normalizeNotes(String notes) {
        return notes == null ? "" : notes.trim();
    }

    private Set<MaintenanceStatus> parseStatuses(String status) {
        String normalized = status.trim()
                .replace(' ', '_')
                .replace('-', '_')
                .toUpperCase(Locale.ROOT);
        if ("IN_WORKSHOP".equals(normalized)) {
            return Set.of(MaintenanceStatus.STARTED, MaintenanceStatus.IN_PROGRESS);
        }
        if ("COMPLETED_HISTORY".equals(normalized)) {
            return Set.of(MaintenanceStatus.COMPLETED);
        }
        try {
            return Set.of(MaintenanceStatus.valueOf(normalized));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported maintenance status: " + status);
        }
    }
}
