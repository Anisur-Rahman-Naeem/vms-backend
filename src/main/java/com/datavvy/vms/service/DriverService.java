package com.datavvy.vms.service;

import com.datavvy.vms.dto.CreateDriverRequest;
import com.datavvy.vms.dto.DriverResponse;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface DriverService {

    DriverResponse createDriver(CreateDriverRequest request, List<MultipartFile> documents);

    DriverResponse updateDriver(Long driverId, CreateDriverRequest request, List<MultipartFile> documents);

    DriverResponse patchDriver(Long driverId, JsonNode patch);

    DriverResponse addDriverDocuments(Long driverId, List<MultipartFile> documents);

    List<DriverResponse> getAllDrivers();

    DriverResponse getDriverById(Long driverId);

    void deleteDriver(Long driverId);

    DriverDocumentDownload getDriverDocument(Long driverId, Long documentId);

    void deleteDriverDocument(Long driverId, Long documentId);

    record DriverDocumentDownload(String originalFilename, String contentType, byte[] contents) {
    }
}
