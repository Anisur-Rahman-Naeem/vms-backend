package com.datavvy.vms.service.impl;

import com.datavvy.vms.exception.FileStorageException;
import com.datavvy.vms.exception.FileTooLargeException;
import com.datavvy.vms.exception.InvalidUploadedFileException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

final class UploadedDocumentValidator {

    private final long maxFileSizeBytes;

    UploadedDocumentValidator(long maxFileSizeBytes) {
        if (maxFileSizeBytes < 1) {
            throw new IllegalStateException("Maximum file size must be greater than zero");
        }
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    ValidatedUpload validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidUploadedFileException("Uploaded document must not be empty");
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new FileTooLargeException(maxFileSizeBytes);
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new FileStorageException("Unable to read uploaded document", ex);
        }
        return validate(file.getOriginalFilename(), content);
    }

    ValidatedUpload validate(String filename, byte[] content) {
        if (content == null || content.length == 0) {
            throw new InvalidUploadedFileException("Uploaded document must not be empty");
        }
        if (content.length > maxFileSizeBytes) {
            throw new FileTooLargeException(maxFileSizeBytes);
        }

        String originalFilename = sanitizeFilename(filename);
        String extension = extensionOf(originalFilename);

        String contentType = detectContentType(content);
        if (contentType == null || !extensionMatches(extension, contentType)) {
            throw new InvalidUploadedFileException("Unsupported or mismatched document format");
        }
        return new ValidatedUpload(originalFilename, extension, contentType, content);
    }

    private String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            throw new InvalidUploadedFileException("Document filename is required");
        }
        String basename = filename.replace('\\', '/');
        basename = basename.substring(basename.lastIndexOf('/') + 1);
        basename = basename.replaceAll("[\\p{Cntrl}]", "_").trim();
        if (basename.isBlank() || basename.equals(".") || basename.equals("..")) {
            throw new InvalidUploadedFileException("Document filename is invalid");
        }
        return basename.length() <= 255 ? basename : basename.substring(basename.length() - 255);
    }

    private String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || dot == filename.length() - 1) {
            throw new InvalidUploadedFileException("Document filename must have a supported extension");
        }
        String extension = filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!Arrays.asList("pdf", "jpg", "jpeg", "png", "gif", "webp").contains(extension)) {
            throw new InvalidUploadedFileException("Supported document formats are PDF, JPEG, PNG, GIF, and WEBP");
        }
        return extension;
    }

    private String detectContentType(byte[] content) {
        if (startsWith(content, new byte[]{'%', 'P', 'D', 'F', '-'})) {
            return "application/pdf";
        }
        if (startsWith(content, new byte[]{
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
        })) {
            return "image/png";
        }
        if (content.length >= 3 && content[0] == (byte) 0xFF
                && content[1] == (byte) 0xD8 && content[2] == (byte) 0xFF) {
            return "image/jpeg";
        }
        if (content.length >= 6) {
            String signature = new String(content, 0, 6, StandardCharsets.US_ASCII);
            if (signature.equals("GIF87a") || signature.equals("GIF89a")) {
                return "image/gif";
            }
        }
        if (content.length >= 12
                && new String(content, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
                && new String(content, 8, 4, StandardCharsets.US_ASCII).equals("WEBP")) {
            return "image/webp";
        }
        return null;
    }

    private boolean startsWith(byte[] content, byte[] signature) {
        if (content.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (content[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    private boolean extensionMatches(String extension, String contentType) {
        return switch (contentType) {
            case "application/pdf" -> extension.equals("pdf");
            case "image/jpeg" -> extension.equals("jpg") || extension.equals("jpeg");
            case "image/png" -> extension.equals("png");
            case "image/gif" -> extension.equals("gif");
            case "image/webp" -> extension.equals("webp");
            default -> false;
        };
    }

    record ValidatedUpload(String originalFilename, String extension, String contentType, byte[] contents) {
    }
}
