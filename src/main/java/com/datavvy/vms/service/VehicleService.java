package com.datavvy.vms.service;

import com.datavvy.vms.dto.VehicleRequest;
import com.datavvy.vms.dto.VehicleResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface VehicleService {

    VehicleResponse createVehicle(VehicleRequest request);

    VehicleResponse createVehicle(VehicleRequest request, List<MultipartFile> documents);

    List<VehicleResponse> getAllVehicles();

    VehicleResponse getVehicleById(Long id);

    VehicleResponse getVehicleByNumber(String vehicleNumber);

    VehicleResponse updateVehicle(Long id, VehicleRequest request);

    VehicleResponse updateVehicle(Long id, VehicleRequest request, List<MultipartFile> documents);

    void deleteVehicle(Long id);

    VehicleDocumentDownload getVehicleDocument(Long vehicleId, Long documentId);

    void deleteVehicleDocument(Long vehicleId, Long documentId);

    record VehicleDocumentDownload(String originalFilename, String contentType, byte[] contents) {
    }
}

