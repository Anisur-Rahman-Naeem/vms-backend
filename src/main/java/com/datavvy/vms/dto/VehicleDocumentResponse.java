package com.datavvy.vms.dto;

import com.datavvy.vms.entity.VehicleDocument;

import java.time.Instant;

public class VehicleDocumentResponse {

    private Long id;
    private String originalFilename;
    private String contentType;
    private long size;
    private Instant uploadedAt;
    private String downloadUrl;

    public static VehicleDocumentResponse fromEntity(VehicleDocument document, Long vehicleId) {
        VehicleDocumentResponse response = new VehicleDocumentResponse();
        response.id = document.getId();
        response.originalFilename = document.getOriginalFilename();
        response.contentType = document.getContentType();
        response.size = document.getSize();
        response.uploadedAt = document.getUploadedAt();
        response.downloadUrl = "/api/vehicles/" + vehicleId + "/documents/" + document.getId();
        return response;
    }

    public Long getId() { return id; }
    public String getOriginalFilename() { return originalFilename; }
    public String getContentType() { return contentType; }
    public long getSize() { return size; }
    public Instant getUploadedAt() { return uploadedAt; }
    public String getDownloadUrl() { return downloadUrl; }
}
