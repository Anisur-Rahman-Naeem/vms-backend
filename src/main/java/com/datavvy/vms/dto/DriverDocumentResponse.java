package com.datavvy.vms.dto;

import com.datavvy.vms.entity.DriverDocument;

import java.time.Instant;

public class DriverDocumentResponse {

    private Long id;
    private String originalFilename;
    private String contentType;
    private long size;
    private Instant uploadedAt;
    private String downloadUrl;

    public static DriverDocumentResponse fromEntity(DriverDocument document, Long driverId) {
        DriverDocumentResponse response = new DriverDocumentResponse();
        response.id = document.getId();
        response.originalFilename = document.getOriginalFilename();
        response.contentType = document.getContentType();
        response.size = document.getSize();
        response.uploadedAt = document.getUploadedAt();
        response.downloadUrl = "/api/drivers/" + driverId + "/documents/" + document.getId();
        return response;
    }

    public Long getId() { return id; }
    public String getOriginalFilename() { return originalFilename; }
    public String getContentType() { return contentType; }
    public long getSize() { return size; }
    public Instant getUploadedAt() { return uploadedAt; }
    public String getDownloadUrl() { return downloadUrl; }
}
