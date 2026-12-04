package com.datavvy.vms.service.impl;

import com.datavvy.vms.service.FileStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.startsWith;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;

class SupabaseDocumentStorageServiceTest {

    @Test
    void reportsMissingSupabaseObjectAsNoSuchFile() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SupabaseDocumentStorageService storage = new SupabaseDocumentStorageService(
                builder, "https://project.supabase.co", "driver-documents", "test-secret", 1024);

        server.expect(requestTo(startsWith(
                        "https://project.supabase.co/storage/v1/object/driver-documents/")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withBadRequest().body(
                        "{\"statusCode\":\"404\",\"error\":\"not_found\","
                                + "\"message\":\"Object not found\",\"code\":\"NoSuchKey\"}"));

        assertThrows(NoSuchFileException.class,
                () -> storage.load("123e4567-e89b-12d3-a456-426614174000.pdf"));
        server.verify();
    }

    @Test
    void uploadsLoadsDeletesAndRestoresDocumentThroughPrivateBucket() throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SupabaseDocumentStorageService storage = new SupabaseDocumentStorageService(
                builder, "https://project.supabase.co", "driver-documents", "test-secret", 1024);
        byte[] contents = "%PDF-1.7\nsample".getBytes(StandardCharsets.US_ASCII);
        String objectPrefix = "https://project.supabase.co/storage/v1/object/driver-documents/";

        server.expect(requestTo(startsWith(
                        objectPrefix)))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("apikey", "test-secret"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-secret"))
                .andExpect(header("x-upsert", "false"))
                .andExpect(content().bytes(contents))
                .andRespond(withSuccess());
        server.expect(requestTo(startsWith(objectPrefix)))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("apikey", "test-secret"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-secret"))
                .andRespond(withSuccess(contents, MediaType.APPLICATION_PDF));
        server.expect(requestTo("https://project.supabase.co/storage/v1/object/driver-documents"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("apikey", "test-secret"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-secret"))
                .andExpect(content().string(startsWith("{\"prefixes\":[\"")))
                .andExpect(content().string(endsWith(".pdf\"]}")))
                .andRespond(withSuccess());
        server.expect(requestTo(startsWith(objectPrefix)))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-upsert", "true"))
                .andExpect(content().bytes(contents))
                .andRespond(withSuccess());

        FileStorageService.StoredFile stored = storage.store(
                new MockMultipartFile("documents", "license.pdf", "application/pdf", contents));
        assertTrue(stored.objectKey().endsWith(".pdf"));
        assertEquals("license.pdf", stored.originalFilename());
        assertEquals("application/pdf", stored.contentType());
        assertEquals(contents.length, stored.size());
        assertArrayEquals(contents, storage.load(stored.objectKey()));
        storage.delete(stored.objectKey());
        storage.restore(stored.objectKey(), contents);

        server.verify();
    }
}
