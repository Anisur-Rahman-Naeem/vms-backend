package com.datavvy.vms.controller;

import com.datavvy.vms.dto.CreateDriverRequest;
import com.datavvy.vms.dto.DriverResponse;
import com.datavvy.vms.service.DriverService;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/drivers")
public class DriverController {

    private final DriverService driverService;

    public DriverController(DriverService driverService) {
        this.driverService = driverService;
    }

    @GetMapping
    public ResponseEntity<List<DriverResponse>> getAllDrivers() {
        return ResponseEntity.ok(driverService.getAllDrivers());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DriverResponse> createDriver(
            @Valid @RequestPart("driver") CreateDriverRequest driverRequest,
            @RequestPart(value = "documents", required = false) List<MultipartFile> documents
    ) {
        DriverResponse response = driverService.createDriver(driverRequest, documents);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping(path = "/{driverId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DriverResponse> updateDriver(
            @PathVariable Long driverId,
            @Valid @RequestPart("driver") CreateDriverRequest driverRequest,
            @RequestPart(value = "documents", required = false) List<MultipartFile> documents
    ) {
        return ResponseEntity.ok(driverService.updateDriver(driverId, driverRequest, documents));
    }

    @PatchMapping(path = "/{driverId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DriverResponse> patchDriver(
            @PathVariable Long driverId,
            @RequestBody JsonNode patch
    ) {
        return ResponseEntity.ok(driverService.patchDriver(driverId, patch));
    }

    @PostMapping(path = "/{driverId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DriverResponse> addDriverDocuments(
            @PathVariable Long driverId,
            @RequestPart("documents") List<MultipartFile> documents
    ) {
        return ResponseEntity.ok(driverService.addDriverDocuments(driverId, documents));
    }

    @GetMapping("/{driverId}")
    public ResponseEntity<DriverResponse> getDriverById(@PathVariable Long driverId) {
        return ResponseEntity.ok(driverService.getDriverById(driverId));
    }

    @DeleteMapping("/{driverId}")
    public ResponseEntity<Void> deleteDriver(@PathVariable Long driverId) {
        driverService.deleteDriver(driverId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{driverId}/documents/{documentId}")
    public ResponseEntity<byte[]> getDriverDocument(
            @PathVariable Long driverId,
            @PathVariable Long documentId
    ) {
        DriverService.DriverDocumentDownload document =
                driverService.getDriverDocument(driverId, documentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(document.originalFilename(), StandardCharsets.UTF_8)
                        .build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(document.contents());
    }

    @DeleteMapping("/{driverId}/documents/{documentId}")
    public ResponseEntity<Void> deleteDriverDocument(
            @PathVariable Long driverId,
            @PathVariable Long documentId
    ) {
        driverService.deleteDriverDocument(driverId, documentId);
        return ResponseEntity.noContent().build();
    }
}