package com.datavvy.vms.service.impl;

import com.datavvy.vms.exception.FileStorageException;
import com.datavvy.vms.service.FileStorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.EnumSet;
import java.util.UUID;

@Service
public class LocalFileStorageService implements FileStorageService {

    private final Path storageDirectory;
    private final UploadedDocumentValidator uploadValidator;

    public LocalFileStorageService(
            @Value("${vms.file-storage.directory:${user.home}/.vms/private-documents}") String directory,
            @Value("${vms.file-storage.max-file-size-bytes:10485760}") long maxFileSizeBytes
    ) {
        this.storageDirectory = Path.of(directory).toAbsolutePath().normalize();
        this.uploadValidator = new UploadedDocumentValidator(maxFileSizeBytes);
        Path workingDirectory = Path.of("").toAbsolutePath().normalize();
        if (storageDirectory.startsWith(workingDirectory)) {
            throw new IllegalStateException("File storage directory must be outside the application working directory");
        }
    }

    @Override
    public StoredFile store(MultipartFile file) {
        UploadedDocumentValidator.ValidatedUpload upload = uploadValidator.validate(file);
        String objectKey = UUID.randomUUID() + "." + upload.extension();
        Path target = storageDirectory.resolve(objectKey).normalize();
        if (!target.startsWith(storageDirectory)) {
            throw new IllegalArgumentException("Invalid stored document identifier");
        }

        try {
            createPrivateDirectory();
            createPrivateFile(target);
            Files.write(target, upload.contents(), StandardOpenOption.WRITE);
        } catch (IOException ex) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException cleanupFailure) {
                ex.addSuppressed(cleanupFailure);
            }
            throw new FileStorageException("Unable to store uploaded document", ex);
        }

        return new StoredFile(objectKey, upload.originalFilename(), upload.contentType(), upload.contents().length);
    }

    private void createPrivateDirectory() throws IOException {
        try {
            Files.createDirectories(storageDirectory, PosixFilePermissions.asFileAttribute(
                    EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE,
                            PosixFilePermission.OWNER_EXECUTE)));
            Files.setPosixFilePermissions(storageDirectory,
                    EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE,
                            PosixFilePermission.OWNER_EXECUTE));
        } catch (UnsupportedOperationException ex) {
            Files.createDirectories(storageDirectory);
        }
    }

    private void createPrivateFile(Path target) throws IOException {
        try {
            Files.createFile(target, PosixFilePermissions.asFileAttribute(
                    EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)));
        } catch (UnsupportedOperationException ex) {
            Files.createFile(target);
        }
    }

    @Override
    public byte[] load(String objectKey) throws IOException {
        return Files.readAllBytes(resolveTarget(objectKey));
    }

    @Override
    public void delete(String objectKey) throws IOException {
        Files.deleteIfExists(resolveTarget(objectKey));
    }

    @Override
    public void restore(String objectKey, byte[] contents) throws IOException {
        if (contents == null) {
            throw new IllegalArgumentException("Stored document contents are required");
        }
        Path target = resolveTarget(objectKey);
        if (Files.exists(target)) {
            return;
        }
        createPrivateDirectory();
        createPrivateFile(target);
        try {
            Files.write(target, contents, StandardOpenOption.WRITE);
        } catch (IOException ex) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException cleanupFailure) {
                ex.addSuppressed(cleanupFailure);
            }
            throw ex;
        }
    }

    private Path resolveTarget(String objectKey) {
        if (objectKey == null || objectKey.isBlank()
                || objectKey.contains("/") || objectKey.contains("\\")
                || !Path.of(objectKey).getFileName().toString().equals(objectKey)
                || objectKey.equals(".") || objectKey.equals("..")) {
            throw new IllegalArgumentException("Invalid stored document identifier");
        }
        Path target = storageDirectory.resolve(objectKey).normalize();
        if (!target.startsWith(storageDirectory)) {
            throw new IllegalArgumentException("Invalid stored document identifier");
        }
        return target;
    }

}
