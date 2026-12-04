package com.datavvy.vms.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface FileStorageService {

    StoredFile store(MultipartFile file);

    byte[] load(String objectKey) throws IOException;

    void delete(String objectKey) throws IOException;

    void restore(String objectKey, byte[] contents) throws IOException;

    record StoredFile(String objectKey, String originalFilename, String contentType, long size) {
    }
}
