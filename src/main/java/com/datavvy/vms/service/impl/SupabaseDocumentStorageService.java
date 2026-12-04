package com.datavvy.vms.service.impl;

import com.datavvy.vms.exception.FileStorageException;
import com.datavvy.vms.service.FileStorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.nio.file.NoSuchFileException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Primary
public class SupabaseDocumentStorageService implements FileStorageService {

    private final RestClient restClient;
    private final UploadedDocumentValidator uploadValidator;
    private final String supabaseUrl;
    private final String bucket;
    private final String secretKey;

    public SupabaseDocumentStorageService(
            RestClient.Builder restClientBuilder,
            @Value("${supabase.url:}") String supabaseUrl,
            @Value("${supabase.storage.bucket:}") String bucket,
            @Value("${supabase.secret-key:}") String secretKey,
            @Value("${vms.file-storage.max-file-size-bytes:10485760}") long maxFileSizeBytes
    ) {
        this.restClient = restClientBuilder.build();
        this.uploadValidator = new UploadedDocumentValidator(maxFileSizeBytes);
        this.supabaseUrl = supabaseUrl == null ? "" : supabaseUrl.replaceAll("/+$", "");
        this.bucket = bucket == null ? "" : bucket.trim();
        this.secretKey = secretKey == null ? "" : secretKey.trim();
    }

    @Override
    public StoredFile store(MultipartFile file) {
        UploadedDocumentValidator.ValidatedUpload upload = uploadValidator.validate(file);
        String objectKey = UUID.randomUUID() + "." + upload.extension();
        uploadObject(objectKey, upload.contentType(), upload.contents(), false);
        return new StoredFile(objectKey, upload.originalFilename(), upload.contentType(),
                upload.contents().length);
    }

    @Override
    public byte[] load(String objectKey) throws IOException {
        requireConfiguration();
        try {
            byte[] contents = restClient.get()
                    .uri(objectUri(validateObjectKey(objectKey)))
                    .headers(this::addAuthHeaders)
                    .retrieve()
                    .body(byte[].class);
            if (contents == null) {
                throw new FileStorageException("Supabase Storage returned an empty response",
                        new IllegalStateException("Missing response body"));
            }
            return contents;
        } catch (RestClientResponseException ex) {
            if (ex.getResponseBodyAsString()
                    .matches("(?s).*\"code\"\\s*:\\s*\"NoSuchKey\".*")) {
                throw new NoSuchFileException(objectKey);
            }
            throw new FileStorageException("Unable to retrieve document from Supabase Storage", ex);
        } catch (RestClientException ex) {
            throw new FileStorageException("Unable to retrieve document from Supabase Storage", ex);
        }
    }

    @Override
    public void delete(String objectKey) throws IOException {
        requireConfiguration();
        try {
            restClient.method(HttpMethod.DELETE)
                    .uri(bucketUri())
                    .headers(this::addAuthHeaders)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("prefixes", List.of(validateObjectKey(objectKey))))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ex) {
            throw new FileStorageException("Unable to delete document from Supabase Storage", ex);
        }
    }

    @Override
    public void restore(String objectKey, byte[] contents) throws IOException {
        String validatedKey = validateObjectKey(objectKey);
        UploadedDocumentValidator.ValidatedUpload upload = uploadValidator.validate(validatedKey, contents);
        uploadObject(validatedKey, upload.contentType(), upload.contents(), true);
    }

    private void uploadObject(String objectKey, String contentType, byte[] contents, boolean upsert) {
        requireConfiguration();
        try {
            restClient.post()
                    .uri(objectUri(objectKey))
                    .headers(this::addAuthHeaders)
                    .contentType(MediaType.parseMediaType(contentType))
                    .header("x-upsert", Boolean.toString(upsert))
                    .body(contents)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ex) {
            throw new FileStorageException("Unable to upload document to Supabase Storage", ex);
        }
    }

    private void addAuthHeaders(HttpHeaders headers) {
        headers.set("apikey", secretKey);
        headers.setBearerAuth(secretKey);
    }

    private URI objectUri(String objectKey) {
        return UriComponentsBuilder.fromUriString(supabaseUrl)
                .pathSegment("storage", "v1", "object", bucket, objectKey)
                .build()
                .encode()
                .toUri();
    }

    private URI bucketUri() {
        return UriComponentsBuilder.fromUriString(supabaseUrl)
                .pathSegment("storage", "v1", "object", bucket)
                .build()
                .encode()
                .toUri();
    }

    private String validateObjectKey(String objectKey) {
        if (objectKey == null || !objectKey.matches(
                "[0-9a-fA-F-]{36}\\.(pdf|jpg|jpeg|png|gif|webp)")) {
            throw new IllegalArgumentException("Invalid stored document identifier");
        }
        return objectKey;
    }

    private void requireConfiguration() {
        if (supabaseUrl.isBlank() || bucket.isBlank() || secretKey.isBlank()) {
            String message = "Supabase Storage is not configured; set SUPABASE_URL, "
                    + "SUPABASE_STORAGE_BUCKET, and SUPABASE_SECRET_KEY";
            IllegalStateException cause = new IllegalStateException("Missing Supabase configuration");
            throw new FileStorageException(message, cause);
        }
        URI projectUri;
        try {
            projectUri = URI.create(supabaseUrl);
        } catch (IllegalArgumentException ex) {
            throw new FileStorageException("SUPABASE_URL is invalid", ex);
        }
        if (!("https".equalsIgnoreCase(projectUri.getScheme()) || "http".equalsIgnoreCase(projectUri.getScheme()))
                || projectUri.getHost() == null) {
            throw new FileStorageException("SUPABASE_URL must be an absolute HTTP or HTTPS URL",
                    new IllegalArgumentException("Invalid Supabase project URL"));
        }
    }
}
