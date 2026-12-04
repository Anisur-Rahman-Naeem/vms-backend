package com.datavvy.vms.service.impl;

import com.datavvy.vms.dto.CreateDriverRequest;
import com.datavvy.vms.dto.DriverResponse;
import com.datavvy.vms.entity.Driver;
import com.datavvy.vms.entity.DriverDocument;
import com.datavvy.vms.entity.Vehicle;
import com.datavvy.vms.exception.DuplicateDriverLicenseException;
import com.datavvy.vms.exception.DriverDocumentNotFoundException;
import com.datavvy.vms.exception.DriverNotFoundException;
import com.datavvy.vms.exception.FileStorageException;
import com.datavvy.vms.exception.VehicleNotFoundException;
import com.datavvy.vms.repository.DriverDocumentRepository;
import com.datavvy.vms.repository.DriverRepository;
import com.datavvy.vms.repository.VehicleRepository;
import com.datavvy.vms.service.DriverService;
import com.datavvy.vms.service.FileStorageService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class DriverServiceImpl implements DriverService {

    private static final Set<String> PATCHABLE_FIELDS = Set.of(
            "fullName",
            "licenseNumber",
            "licenseClass",
            "licenseExpiryDate",
            "phone",
            "email",
            "department",
            "status",
            "assignedVehicleId",
            "yearsExperience",
            "notes");

    private final DriverRepository driverRepository;
    private final DriverDocumentRepository documentRepository;
    private final VehicleRepository vehicleRepository;
    private final FileStorageService documentStorageService;
    private final Validator validator;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public DriverServiceImpl(
            DriverRepository driverRepository,
            DriverDocumentRepository documentRepository,
            VehicleRepository vehicleRepository,
            FileStorageService documentStorageService,
            Validator validator,
            ObjectMapper objectMapper,
            PlatformTransactionManager transactionManager
    ) {
        this.driverRepository = driverRepository;
        this.documentRepository = documentRepository;
        this.vehicleRepository = vehicleRepository;
        this.documentStorageService = documentStorageService;
        this.validator = validator;
        this.objectMapper = objectMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public DriverResponse createDriver(CreateDriverRequest request, List<MultipartFile> documents) {
        validateRequest(request);

        String licenseNumber = request.getLicenseNumber().trim().toUpperCase(Locale.ROOT);
        if (driverRepository.existsByLicenseNumber(licenseNumber)) {
            throw new DuplicateDriverLicenseException(licenseNumber);
        }

        List<String> uploadedKeys = new ArrayList<>();
        try {
            return transactionTemplate.execute(status ->
                    createWithinTransaction(request, documents, uploadedKeys));
        } catch (RuntimeException | Error failure) {
            removeUploadedFiles(uploadedKeys, failure);
            if (failure instanceof DataIntegrityViolationException
                    && driverRepository.existsByLicenseNumber(licenseNumber)) {
                throw new DuplicateDriverLicenseException(licenseNumber);
            }
            throw failure;
        }
    }

    @Override
    public DriverResponse updateDriver(
            Long driverId,
            CreateDriverRequest request,
            List<MultipartFile> documents
    ) {
        validateRequest(request);

        String licenseNumber = request.getLicenseNumber().trim().toUpperCase(Locale.ROOT);
        if (driverRepository.existsByLicenseNumberAndIdNot(licenseNumber, driverId)) {
            throw new DuplicateDriverLicenseException(licenseNumber);
        }

        List<String> uploadedKeys = new ArrayList<>();
        try {
            return transactionTemplate.execute(status -> {
                Driver driver = driverRepository.findById(driverId)
                        .orElseThrow(() -> new DriverNotFoundException(driverId));
                applyRequest(driver, request);
                Driver savedDriver = driverRepository.saveAndFlush(driver);

                if (documents != null) {
                    for (MultipartFile file : documents) {
                        FileStorageService.StoredFile storedFile = documentStorageService.store(file);
                        uploadedKeys.add(storedFile.objectKey());

                        DriverDocument document = new DriverDocument();
                        document.setDriver(savedDriver);
                        document.setOriginalFilename(storedFile.originalFilename());
                        document.setStorageKey(storedFile.objectKey());
                        document.setContentType(storedFile.contentType());
                        document.setSize(storedFile.size());
                        documentRepository.save(document);
                    }
                }

                List<DriverDocument> allDocuments =
                        documentRepository.findAllByDriver_IdOrderByIdAsc(driverId);
                return DriverResponse.fromEntity(savedDriver, allDocuments);
            });
        } catch (RuntimeException | Error failure) {
            removeUploadedFiles(uploadedKeys, failure);
            if (failure instanceof DataIntegrityViolationException
                    && driverRepository.existsByLicenseNumberAndIdNot(licenseNumber, driverId)) {
                throw new DuplicateDriverLicenseException(licenseNumber);
            }
            throw failure;
        }
    }

    @Override
    public DriverResponse patchDriver(Long driverId, JsonNode patch) {
        if (patch == null || !patch.isObject() || patch.isEmpty()) {
            throw new IllegalArgumentException("Patch body must be a non-empty JSON object");
        }
        patch.fieldNames().forEachRemaining(field -> {
            if (!PATCHABLE_FIELDS.contains(field)) {
                throw new IllegalArgumentException("Driver field cannot be patched: " + field);
            }
        });

        String[] requestedLicenseNumber = new String[1];
        try {
            return transactionTemplate.execute(status -> {
                Driver driver = driverRepository.findById(driverId)
                        .orElseThrow(() -> new DriverNotFoundException(driverId));
                CreateDriverRequest request = mergePatch(driver, patch);
                validatePatchRequest(request, patch);

                String licenseNumber = request.getLicenseNumber().trim().toUpperCase(Locale.ROOT);
                requestedLicenseNumber[0] = licenseNumber;
                if (driverRepository.existsByLicenseNumberAndIdNot(licenseNumber, driverId)) {
                    throw new DuplicateDriverLicenseException(licenseNumber);
                }

                applyRequest(driver, request);
                Driver savedDriver = driverRepository.saveAndFlush(driver);
                List<DriverDocument> documents =
                        documentRepository.findAllByDriver_IdOrderByIdAsc(driverId);
                return DriverResponse.fromEntity(savedDriver, documents);
            });
        } catch (DataIntegrityViolationException failure) {
            if (requestedLicenseNumber[0] != null
                    && driverRepository.existsByLicenseNumberAndIdNot(
                            requestedLicenseNumber[0], driverId)) {
                throw new DuplicateDriverLicenseException(requestedLicenseNumber[0]);
            }
            throw failure;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<DriverResponse> getAllDrivers() {
        return driverRepository.findAll().stream()
                .map(driver -> DriverResponse.fromEntity(
                        driver,
                        documentRepository.findAllByDriver_IdOrderByIdAsc(driver.getId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DriverResponse getDriverById(Long driverId) {
        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new DriverNotFoundException(driverId));
        List<DriverDocument> documents = documentRepository.findAllByDriver_IdOrderByIdAsc(driverId);
        return DriverResponse.fromEntity(driver, documents);
    }

    @Override
    public void deleteDriver(Long driverId) {
        List<DeletedFile> deletedFiles = new ArrayList<>();
        try {
            transactionTemplate.execute(status -> {
                Driver driver = driverRepository.findById(driverId)
                        .orElseThrow(() -> new DriverNotFoundException(driverId));
                List<DriverDocument> documents =
                        documentRepository.findAllByDriver_IdOrderByIdAsc(driverId);
                List<DeletedFile> snapshots = snapshotFiles(documents);

                if (driver.getAssignedVehicle() != null) {
                    DriverVehicleAssignmentSupport.clearVehicleAssignment(
                            driverRepository, driver.getAssignedVehicle());
                }
                documentRepository.deleteAll(documents);
                documentRepository.flush();
                driverRepository.delete(driver);
                driverRepository.flush();
                deleteStoredFiles(snapshots, deletedFiles);
                return null;
            });
        } catch (RuntimeException | Error failure) {
            restoreFiles(deletedFiles, failure);
            throw failure;
        }
    }

    @Override
    public DriverResponse addDriverDocuments(Long driverId, List<MultipartFile> files) {
        List<String> uploadedKeys = new ArrayList<>();
        try {
            return transactionTemplate.execute(status -> {
                Driver driver = driverRepository.findById(driverId)
                        .orElseThrow(() -> new DriverNotFoundException(driverId));
                if (files != null) {
                    for (MultipartFile file : files) {
                        FileStorageService.StoredFile storedFile = documentStorageService.store(file);
                        uploadedKeys.add(storedFile.objectKey());

                        DriverDocument document = new DriverDocument();
                        document.setDriver(driver);
                        document.setOriginalFilename(storedFile.originalFilename());
                        document.setStorageKey(storedFile.objectKey());
                        document.setContentType(storedFile.contentType());
                        document.setSize(storedFile.size());
                        documentRepository.save(document);
                    }
                }
                List<DriverDocument> documents =
                        documentRepository.findAllByDriver_IdOrderByIdAsc(driverId);
                return DriverResponse.fromEntity(driver, documents);
            });
        } catch (RuntimeException | Error failure) {
            removeUploadedFiles(uploadedKeys, failure);
            throw failure;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public DriverDocumentDownload getDriverDocument(Long driverId, Long documentId) {
        DriverDocument document = documentRepository.findByIdAndDriver_Id(documentId, driverId)
                .orElseThrow(() -> new DriverDocumentNotFoundException(documentId));
        try {
            return new DriverDocumentDownload(document.getOriginalFilename(), document.getContentType(),
                    documentStorageService.load(document.getStorageKey()));
        } catch (IOException ex) {
            throw new FileStorageException("Unable to read stored driver document", ex);
        }
    }

    @Override
    public void deleteDriverDocument(Long driverId, Long documentId) {
        List<DeletedFile> deletedFiles = new ArrayList<>();
        try {
            transactionTemplate.execute(status -> {
                DriverDocument document = documentRepository.findByIdAndDriver_Id(documentId, driverId)
                        .orElseThrow(() -> new DriverDocumentNotFoundException(documentId));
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

    private DriverResponse createWithinTransaction(
            CreateDriverRequest request,
            List<MultipartFile> files,
            List<String> uploadedKeys
    ) {
        Driver driver = new Driver();
        applyRequest(driver, request);

        Driver savedDriver = driverRepository.saveAndFlush(driver);
        List<DriverDocument> savedDocuments = new ArrayList<>();
        if (files != null) {
            for (MultipartFile file : files) {
                FileStorageService.StoredFile storedFile = documentStorageService.store(file);
                uploadedKeys.add(storedFile.objectKey());

                DriverDocument document = new DriverDocument();
                document.setDriver(savedDriver);
                document.setOriginalFilename(storedFile.originalFilename());
                document.setStorageKey(storedFile.objectKey());
                document.setContentType(storedFile.contentType());
                document.setSize(storedFile.size());
                savedDocuments.add(documentRepository.save(document));
            }
        }

        return DriverResponse.fromEntity(savedDriver, savedDocuments);
    }

    private void applyRequest(Driver driver, CreateDriverRequest request) {
        driver.setFullName(request.getFullName().trim());
        driver.setLicenseNumber(request.getLicenseNumber().trim().toUpperCase(Locale.ROOT));
        driver.setLicenseClass(request.getLicenseClass().trim());
        driver.setLicenseExpiryDate(request.getLicenseExpiryDate());
        driver.setPhone(request.getPhone().trim());
        driver.setEmail(trimToNull(request.getEmail()));
        driver.setDepartment(trimToNull(request.getDepartment()));
        driver.setStatus(request.getStatus().trim().toUpperCase(Locale.ROOT));
        driver.setYearsExperience(request.getYearsExperience());
        driver.setNotes(trimToNull(request.getNotes()));

        Vehicle assignedVehicle = request.getAssignedVehicleId() == null
                ? null
                : vehicleRepository.findById(request.getAssignedVehicleId())
                        .orElseThrow(() -> new VehicleNotFoundException(request.getAssignedVehicleId()));
        DriverVehicleAssignmentSupport.assignDriverToVehicle(
                driverRepository,
                driver,
                assignedVehicle);
    }

    private CreateDriverRequest mergePatch(Driver driver, JsonNode patch) {
        CreateDriverRequest current = new CreateDriverRequest();
        current.setFullName(driver.getFullName());
        current.setLicenseNumber(driver.getLicenseNumber());
        current.setLicenseClass(driver.getLicenseClass());
        current.setLicenseExpiryDate(driver.getLicenseExpiryDate());
        current.setPhone(driver.getPhone());
        current.setEmail(driver.getEmail());
        current.setDepartment(driver.getDepartment());
        current.setStatus(driver.getStatus());
        current.setAssignedVehicleId(
                driver.getAssignedVehicle() == null ? null : driver.getAssignedVehicle().getId());
        current.setYearsExperience(driver.getYearsExperience());
        current.setNotes(driver.getNotes());

        ObjectNode merged = objectMapper.valueToTree(current);
        patch.fields().forEachRemaining(entry -> merged.set(entry.getKey(), entry.getValue()));
        try {
            return objectMapper.treeToValue(merged, CreateDriverRequest.class);
        } catch (JsonProcessingException failure) {
            throw new IllegalArgumentException(
                    "Patch contains an invalid or unknown field", failure);
        }
    }

    private void validatePatchRequest(CreateDriverRequest request, JsonNode patch) {
        Set<ConstraintViolation<CreateDriverRequest>> violations = new HashSet<>();
        patch.fieldNames().forEachRemaining(field ->
                violations.addAll(validator.validateProperty(request, field)));
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }

    private void validateRequest(CreateDriverRequest request) {
        Set<ConstraintViolation<CreateDriverRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void removeUploadedFiles(List<String> uploadedKeys, Throwable failure) {
        for (String objectKey : uploadedKeys) {
            try {
                documentStorageService.delete(objectKey);
            } catch (IOException | RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
        }
    }

    private List<DeletedFile> snapshotFiles(List<DriverDocument> documents) {
        List<DeletedFile> snapshots = new ArrayList<>();
        for (DriverDocument document : documents) {
            try {
                snapshots.add(new DeletedFile(document.getStorageKey(),
                        documentStorageService.load(document.getStorageKey())));
            } catch (NoSuchFileException ignored) {
                // Remove stale metadata when the object has already disappeared from storage.
            } catch (IOException ex) {
                throw new FileStorageException("Unable to read stored driver document before deletion", ex);
            }
        }
        return snapshots;
    }

    private void deleteStoredFiles(List<DeletedFile> snapshots, List<DeletedFile> deletedFiles) {
        for (DeletedFile snapshot : snapshots) {
            deletedFiles.add(snapshot);
            try {
                documentStorageService.delete(snapshot.objectKey());
            } catch (IOException ex) {
                throw new FileStorageException("Unable to delete stored driver document", ex);
            }
        }
    }

    private void restoreFiles(List<DeletedFile> deletedFiles, Throwable failure) {
        for (DeletedFile deletedFile : deletedFiles) {
            try {
                documentStorageService.restore(deletedFile.objectKey(), deletedFile.contents());
            } catch (IOException | RuntimeException restoreFailure) {
                failure.addSuppressed(restoreFailure);
            }
        }
    }

    private record DeletedFile(String objectKey, byte[] contents) {
    }
}
