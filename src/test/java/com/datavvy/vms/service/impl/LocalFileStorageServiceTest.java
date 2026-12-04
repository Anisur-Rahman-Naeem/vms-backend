package com.datavvy.vms.service.impl;

import com.datavvy.vms.exception.FileTooLargeException;
import com.datavvy.vms.exception.InvalidUploadedFileException;
import com.datavvy.vms.service.FileStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalFileStorageServiceTest {

    @TempDir
    Path storageDirectory;

    @Test
    void storesPdfWithDetectedTypeAndSafeGeneratedKey() throws Exception {
        LocalFileStorageService storage = new LocalFileStorageService(storageDirectory.toString(), 1024);
        MockMultipartFile file = new MockMultipartFile(
                "documents", "..\\private\\license.pdf", "image/png",
                "%PDF-1.7\nprivate".getBytes(StandardCharsets.US_ASCII));

        FileStorageService.StoredFile stored = storage.store(file);

        assertEquals("license.pdf", stored.originalFilename());
        assertEquals("application/pdf", stored.contentType());
        assertFalse(stored.objectKey().contains(".."));
        assertTrue(Files.exists(storageDirectory.resolve(stored.objectKey())));
        assertArrayEquals(file.getBytes(), storage.load(stored.objectKey()));

        storage.delete(stored.objectKey());
        assertFalse(Files.exists(storageDirectory.resolve(stored.objectKey())));
        storage.restore(stored.objectKey(), file.getBytes());
        assertArrayEquals(file.getBytes(), storage.load(stored.objectKey()));
        storage.delete(stored.objectKey());
    }

    @Test
    void rejectsUnsupportedExtensionsAndMismatchedContent() {
        LocalFileStorageService storage = new LocalFileStorageService(storageDirectory.toString(), 1024);
        MockMultipartFile unsupported = new MockMultipartFile(
                "documents", "script.exe", "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));
        MockMultipartFile mismatched = new MockMultipartFile(
                "documents", "image.png", "image/png", "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));

        assertThrows(InvalidUploadedFileException.class, () -> storage.store(unsupported));
        assertThrows(InvalidUploadedFileException.class, () -> storage.store(mismatched));
    }

    @Test
    void rejectsEmptyAndOversizedFiles() {
        LocalFileStorageService storage = new LocalFileStorageService(storageDirectory.toString(), 8);
        MockMultipartFile empty = new MockMultipartFile("documents", "empty.pdf", "application/pdf", new byte[0]);
        MockMultipartFile oversized = new MockMultipartFile(
                "documents", "large.pdf", "application/pdf", "%PDF-1.7-too-large".getBytes(StandardCharsets.US_ASCII));

        assertThrows(InvalidUploadedFileException.class, () -> storage.store(empty));
        assertThrows(FileTooLargeException.class, () -> storage.store(oversized));
    }
}
