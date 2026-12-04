package com.datavvy.vms.service.impl;

import com.datavvy.vms.dto.VehicleRequest;
import com.datavvy.vms.dto.VehicleResponse;
import com.datavvy.vms.entity.Driver;
import com.datavvy.vms.entity.Vehicle;
import com.datavvy.vms.entity.VehicleDocument;
import com.datavvy.vms.exception.DuplicateVinException;
import com.datavvy.vms.exception.DuplicateVehicleNumberException;
import com.datavvy.vms.exception.DriverNotFoundException;
import com.datavvy.vms.exception.FileStorageException;
import com.datavvy.vms.exception.VehicleNotFoundException;
import com.datavvy.vms.repository.DriverRepository;
import com.datavvy.vms.repository.VehicleDocumentRepository;
import com.datavvy.vms.repository.VehicleRepository;
import com.datavvy.vms.service.FileStorageService;
import com.datavvy.vms.service.VehicleService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
public class VehicleServiceImpl implements VehicleService {

    private final VehicleRepository vehicleRepository;
    private final VehicleDocumentRepository documentRepository;
    private final DriverRepository driverRepository;
    private final FileStorageService fileStorageService;
    private final Validator validator;
    private final TransactionTemplate transactionTemplate;

    public VehicleServiceImpl(
            VehicleRepository vehicleRepository,
            VehicleDocumentRepository documentRepository,
            DriverRepository driverRepository,
            FileStorageService fileStorageService,
            Validator validator,
            PlatformTransactionManager transactionManager
    ) {
        this.vehicleRepository = vehicleRepository;
        this.documentRepository = documentRepository;
        this.driverRepository = driverRepository;
        this.fileStorageService = fileStorageService;
        this.validator = validator;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public VehicleResponse createVehicle(VehicleRequest request) {
        return createVehicle(request, null);
    }

    @Override
    public VehicleResponse createVehicle(VehicleRequest request, List<MultipartFile> documents) {
        validateRequest(request);
        String number = normalizeVehicleNumber(request.getVehicleNumber());
        String vin = normalizeVin(request.getVin());
        ensureUnique(number, vin, null);

        List<String> uploadedKeys = new ArrayList<>();
        try {
            return transactionTemplate.execute(status -> {
                Vehicle vehicle = mapToEntity(new Vehicle(), request, number, vin);
                Vehicle savedVehicle = vehicleRepository.saveAndFlush(vehicle);
                applyDriverAssignment(request, savedVehicle);
                saveDocuments(savedVehicle, documents, uploadedKeys);
                return toResponse(savedVehicle);
            });
        } catch (RuntimeException | Error failure) {
            removeUploadedFiles(uploadedKeys, failure);
            rethrowDuplicateIfNecessary(failure, number, vin, null);
            throw failure;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleResponse> getAllVehicles() {
        return vehicleRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleResponse getVehicleById(Long id) {
        return toResponse(findVehicle(id));
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleResponse getVehicleByNumber(String vehicleNumber) {
        String normalizedNumber = normalizeVehicleNumber(vehicleNumber);
        return toResponse(
                vehicleRepository.findByVehicleNumber(normalizedNumber)
                        .orElseThrow(() -> new VehicleNotFoundException(
                                "Vehicle not found with number: " + normalizedNumber))
        );
    }

    @Override
    public VehicleResponse updateVehicle(Long id, VehicleRequest request) {
        return updateVehicle(id, request, null);
    }

    @Override
    public VehicleResponse updateVehicle(Long id, VehicleRequest request, List<MultipartFile> documents) {
        validateRequest(request);
        String number = normalizeVehicleNumber(request.getVehicleNumber());
        String vin = normalizeVin(request.getVin());

        Vehicle current = findVehicle(id);
        ensureUnique(number, vin, id);

        List<String> uploadedKeys = new ArrayList<>();
        try {
            return transactionTemplate.execute(status -> {
                Vehicle existing = findVehicle(id);
                mapToEntity(existing, request, number, vin);
                Vehicle savedVehicle = vehicleRepository.saveAndFlush(existing);
                applyDriverAssignment(request, savedVehicle);
                saveDocuments(savedVehicle, documents, uploadedKeys);
                return toResponse(savedVehicle);
            });
        } catch (RuntimeException | Error failure) {
            removeUploadedFiles(uploadedKeys, failure);
            rethrowDuplicateIfNecessary(failure, number, vin, id);
            throw failure;
        }
    }

    @Override
    public void deleteVehicle(Long id) {
        List<DeletedFile> deletedFiles = new ArrayList<>();
        try {
            transactionTemplate.execute(status -> {
                Vehicle vehicle = findVehicle(id);
                List<VehicleDocument> documents = documentRepository.findAllByVehicle_IdOrderByIdAsc(id);
                List<DeletedFile> snapshots = snapshotFiles(documents);

                documentRepository.deleteAll(documents);
                documentRepository.flush();
                driverRepository.clearVehicleAssignment(id);
                vehicleRepository.delete(vehicle);
                vehicleRepository.flush();

                deleteStoredFiles(snapshots, deletedFiles);
                return null;
            });
        } catch (RuntimeException | Error failure) {
            restoreFiles(deletedFiles, failure);
            throw failure;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleDocumentDownload getVehicleDocument(Long vehicleId, Long documentId) {
        VehicleDocument document = documentRepository.findByIdAndVehicle_Id(documentId, vehicleId)
                .orElseThrow(() -> new VehicleNotFoundException("Vehicle document not found"));
        try {
            return new VehicleDocumentDownload(document.getOriginalFilename(), document.getContentType(),
                    fileStorageService.load(document.getStorageKey()));
        } catch (IOException ex) {
            throw new FileStorageException("Unable to read stored vehicle document", ex);
        }
    }

    @Override
    public void deleteVehicleDocument(Long vehicleId, Long documentId) {
        List<DeletedFile> deletedFiles = new ArrayList<>();
        try {
            transactionTemplate.execute(status -> {
                VehicleDocument document = documentRepository.findByIdAndVehicle_Id(documentId, vehicleId)
                        .orElseThrow(() -> new VehicleNotFoundException("Vehicle document not found"));
                List<DeletedFile> snapshots = snapshotFiles(List.of(document));
                documentRepository.delete(document);
                documentRepository.flush();
                deleteStoredFiles(snapshots, deletedFiles);
                return null;
            });
        } catch (RuntimeException | Error failure) {
            restoreFiles(deletedFiles, failure);
            throw failure;
        }
    }

    private void validateRequest(VehicleRequest request) {
        Set<ConstraintViolation<VehicleRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }

    private void ensureUnique(String number, String vin, Long currentId) {
        vehicleRepository.findByVehicleNumber(number)
                .filter(vehicle -> !Objects.equals(vehicle.getId(), currentId))
                .ifPresent(vehicle -> {
                    throw new DuplicateVehicleNumberException(number);
                });
        vehicleRepository.findByVinIgnoreCase(vin)
                .filter(vehicle -> !Objects.equals(vehicle.getId(), currentId))
                .ifPresent(vehicle -> {
                    throw new DuplicateVinException(vin);
                });
    }

    private Vehicle mapToEntity(Vehicle vehicle, VehicleRequest request, String number, String vin) {
        vehicle.setVehicleNumber(number);
        vehicle.setCompany(normalizeCompany(request.getCompany(), request.getDepartment()));
        vehicle.setType(normalizeType(request.getType()));
        vehicle.setBrand(request.getBrand().trim());
        vehicle.setModel(request.getModel().trim());
        vehicle.setStatus(normalizeStatus(request.getStatus()));
        vehicle.setVin(vin);
        vehicle.setYear(request.getYear());
        vehicle.setFuelType(request.getFuelType().trim().toUpperCase(Locale.ROOT));
        vehicle.setMileage(request.getMileage());
        vehicle.setAssignedDriver(normalizeAssignedDriver(request.getAssignedDriver()));
        vehicle.setDepartment(trim(request.getDepartment()));
        vehicle.setLastServiceDate(request.getLastServiceDate());
        vehicle.setNotes(trim(request.getNotes()));
        return vehicle;
    }

    private VehicleResponse toResponse(Vehicle vehicle) {
        List<VehicleDocument> documents =
                documentRepository.findAllByVehicle_IdOrderByIdAsc(vehicle.getId());
        Long assignedDriverId = driverRepository.findAllByAssignedVehicle_Id(vehicle.getId())
                .stream()
                .filter(driver -> vehicle.getAssignedDriver() != null
                        && driver.getFullName().equalsIgnoreCase(vehicle.getAssignedDriver()))
                .map(Driver::getId)
                .findFirst()
                .orElse(null);
        return VehicleResponse.fromEntity(vehicle, documents, assignedDriverId);
    }

    private void applyDriverAssignment(VehicleRequest request, Vehicle vehicle) {
        if (request.getAssignedDriverId() != null) {
            Driver driver = driverRepository.findById(request.getAssignedDriverId())
                    .orElseThrow(() -> new DriverNotFoundException(request.getAssignedDriverId()));
            DriverVehicleAssignmentSupport.assignDriverToVehicle(driverRepository, driver, vehicle);
        } else if ("Unassigned".equals(normalizeAssignedDriver(request.getAssignedDriver()))) {
            DriverVehicleAssignmentSupport.clearVehicleAssignment(driverRepository, vehicle);
        }
    }

    private void saveDocuments(Vehicle vehicle, List<MultipartFile> files, List<String> uploadedKeys) {
        if (files == null) {
            return;
        }
        for (MultipartFile file : files) {
            FileStorageService.StoredFile storedFile = fileStorageService.store(file);
            uploadedKeys.add(storedFile.objectKey());

            VehicleDocument document = new VehicleDocument();
            document.setVehicle(vehicle);
            document.setOriginalFilename(storedFile.originalFilename());
            document.setStorageKey(storedFile.objectKey());
            document.setContentType(storedFile.contentType());
            document.setSize(storedFile.size());
            documentRepository.saveAndFlush(document);
        }
    }

    private Vehicle findVehicle(Long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new VehicleNotFoundException(id));
    }

    private List<DeletedFile> snapshotFiles(List<VehicleDocument> documents) {
        List<DeletedFile> snapshots = new ArrayList<>();
        for (VehicleDocument document : documents) {
            try {
                snapshots.add(new DeletedFile(document.getStorageKey(),
                        fileStorageService.load(document.getStorageKey())));
            } catch (NoSuchFileException ignored) {
                // Remove stale metadata when the object has already disappeared from storage.
            } catch (IOException ex) {
                throw new FileStorageException("Unable to read stored vehicle document before deletion", ex);
            }
        }
        return snapshots;
    }

    private void deleteStoredFiles(List<DeletedFile> snapshots, List<DeletedFile> deletedFiles) {
        for (DeletedFile snapshot : snapshots) {
            deletedFiles.add(snapshot);
            try {
                fileStorageService.delete(snapshot.objectKey());
            } catch (IOException ex) {
                throw new FileStorageException("Unable to delete stored vehicle document", ex);
            }
        }
    }

    private void restoreFiles(List<DeletedFile> deletedFiles, Throwable failure) {
        for (DeletedFile deletedFile : deletedFiles) {
            try {
                fileStorageService.restore(deletedFile.objectKey(), deletedFile.contents());
            } catch (IOException | RuntimeException restoreFailure) {
                failure.addSuppressed(restoreFailure);
            }
        }
    }

    private void removeUploadedFiles(List<String> uploadedKeys, Throwable failure) {
        for (String objectKey : uploadedKeys) {
            try {
                fileStorageService.delete(objectKey);
            } catch (IOException | RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
        }
    }

    private void rethrowDuplicateIfNecessary(
            Throwable failure,
            String number,
            String vin,
            Long currentId
    ) {
        if (!(failure instanceof DataIntegrityViolationException)) {
            return;
        }
        try {
            ensureUnique(number, vin, currentId);
        } catch (DuplicateVehicleNumberException | DuplicateVinException duplicate) {
            throw duplicate;
        }
    }

    private String normalizeVehicleNumber(String vehicleNumber) {
        if (vehicleNumber == null || vehicleNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Vehicle number cannot be null or empty");
        }
        return vehicleNumber.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeVin(String vin) {
        return vin.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeCompany(String company, String department) {
        String normalizedCompany = trim(company);
        if (normalizedCompany == null || normalizedCompany.isBlank()) {
            String normalizedDepartment = trim(department);
            return normalizedDepartment == null || normalizedDepartment.isBlank()
                    ? "Datavvy" : normalizedDepartment;
        }
        return normalizedCompany;
    }

    private String normalizeAssignedDriver(String assignedDriver) {
        String normalized = trim(assignedDriver);
        return normalized == null || normalized.isBlank() ? "Unassigned" : normalized;
    }

    private String normalizeType(String type) {
        return switch (enumToken(type)) {
            case "SEDAN" -> "SEDAN";
            case "SUV" -> "SUV";
            case "TRUCK" -> "TRUCK";
            case "VAN" -> "VAN";
            case "ELECTRICTRUCK" -> "ELECTRIC_TRUCK";
            default -> throw new IllegalArgumentException("Unsupported vehicle type");
        };
    }

    private String normalizeStatus(String status) {
        return switch (enumToken(status)) {
            case "ACTIVE" -> "ACTIVE";
            case "MAINTENANCE" -> "MAINTENANCE";
            case "INTRANSIT" -> "IN_TRANSIT";
            case "RETIRED", "INACTIVE" -> "RETIRED";
            default -> throw new IllegalArgumentException("Unsupported vehicle status");
        };
    }

    private String enumToken(String value) {
        return value.trim().toUpperCase(Locale.ROOT).replaceAll("[_ -]", "");
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private record DeletedFile(String objectKey, byte[] contents) {
    }
}
