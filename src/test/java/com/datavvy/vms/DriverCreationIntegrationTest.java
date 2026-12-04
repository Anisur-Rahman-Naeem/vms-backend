package com.datavvy.vms;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.datavvy.vms.repository.DriverDocumentRepository;
import com.datavvy.vms.repository.DriverRepository;
import com.datavvy.vms.repository.VehicleDocumentRepository;
import com.datavvy.vms.repository.VehicleRepository;
import com.datavvy.vms.dto.VehicleRequest;
import com.datavvy.vms.exception.FileTooLargeException;
import com.datavvy.vms.service.FileStorageService;
import com.datavvy.vms.exception.FileStorageException;
import com.datavvy.vms.exception.InvalidUploadedFileException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.nullValue;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:driver_creation_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "vms.file-storage.directory=${java.io.tmpdir}/vms-driver-creation-test-storage"
})
@AutoConfigureMockMvc
class DriverCreationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DriverRepository driverRepository;

    @Autowired
    private DriverDocumentRepository documentRepository;

    @Autowired
    private VehicleDocumentRepository vehicleDocumentRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @MockBean
    private FileStorageService documentStorageService;

    @BeforeEach
    void cleanUp() {
        documentRepository.deleteAll();
        driverRepository.deleteAll();
        vehicleDocumentRepository.deleteAll();
        vehicleRepository.deleteAll();
        reset(documentStorageService);
    }

    @Test
    void assigningDriversFromDriverProfileReplacesExistingVehicleAssignment() throws Exception {
        long vehicleId = createVehicle("ASSIGN-VEHICLE-1");
        long firstDriverId = createDriver("First Driver", "DL-ASSIGN-1", vehicleId);

        mockMvc.perform(get("/api/vehicles/{vehicleId}", vehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("First Driver"))
                .andExpect(jsonPath("$.assignedDriverId").value(firstDriverId));

        long secondDriverId = createDriver("Second Driver", "DL-ASSIGN-2", vehicleId);

        mockMvc.perform(get("/api/drivers/{driverId}", firstDriverId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedVehicleId").value(nullValue()));
        mockMvc.perform(get("/api/vehicles/{vehicleId}", vehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Second Driver"))
                .andExpect(jsonPath("$.assignedDriverId").value(secondDriverId));
    }

    @Test
    void updatingDriverAssignmentMovesAndUnassignsDriver() throws Exception {
        long firstVehicleId = createVehicle("ASSIGN-VEHICLE-2");
        long secondVehicleId = createVehicle("ASSIGN-VEHICLE-3");
        long driverId = createDriver("Moving Driver", "DL-MOVE-1", firstVehicleId);

        mockMvc.perform(driverUpdateRequest(
                        driverId,
                        validDriver("Moving Driver", "DL-MOVE-1", secondVehicleId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedVehicleId").value(secondVehicleId));

        mockMvc.perform(get("/api/vehicles/{vehicleId}", firstVehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Unassigned"));
        mockMvc.perform(get("/api/vehicles/{vehicleId}", secondVehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Moving Driver"))
                .andExpect(jsonPath("$.assignedDriverId").value(driverId));

        mockMvc.perform(driverUpdateRequest(
                        driverId,
                        validDriver("Moving Driver", "DL-MOVE-1", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedVehicleId").value(nullValue()));
        mockMvc.perform(get("/api/vehicles/{vehicleId}", secondVehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Unassigned"));
    }

    @Test
    void patchingDriverAssignmentMovesAndUnassignsWithoutReplacingOtherFields() throws Exception {
        long firstVehicleId = createVehicle("PATCH-ASSIGN-VEHICLE-1");
        long secondVehicleId = createVehicle("PATCH-ASSIGN-VEHICLE-2");
        long driverId = createDriver("Patch Driver", "DL-PATCH-ASSIGN", firstVehicleId);

        mockMvc.perform(patch("/api/drivers/{driverId}", driverId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignedVehicleId\":" + secondVehicleId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Patch Driver"))
                .andExpect(jsonPath("$.licenseNumber").value("DL-PATCH-ASSIGN"))
                .andExpect(jsonPath("$.assignedVehicleId").value(secondVehicleId));

        mockMvc.perform(get("/api/vehicles/{vehicleId}", firstVehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Unassigned"));
        mockMvc.perform(get("/api/vehicles/{vehicleId}", secondVehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Patch Driver"))
                .andExpect(jsonPath("$.assignedDriverId").value(driverId));

        mockMvc.perform(patch("/api/drivers/{driverId}", driverId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignedVehicleId\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedVehicleId").value(nullValue()));
        mockMvc.perform(get("/api/vehicles/{vehicleId}", secondVehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Unassigned"));
    }

    @Test
    void assigningDriverFromVehicleFormMovesItAndReplacesTargetDriver() throws Exception {
        long firstVehicleId = createVehicle("ASSIGN-VEHICLE-4");
        long secondVehicleId = createVehicle("ASSIGN-VEHICLE-5");
        long movingDriverId = createDriver("Moving Driver", "DL-MOVE-2", firstVehicleId);
        long displacedDriverId = createDriver("Displaced Driver", "DL-DISPLACED", secondVehicleId);

        mockMvc.perform(put("/api/vehicles/{vehicleId}", secondVehicleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                vehicleRequest("ASSIGN-VEHICLE-5", "Moving Driver", movingDriverId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Moving Driver"))
                .andExpect(jsonPath("$.assignedDriverId").value(movingDriverId));

        mockMvc.perform(get("/api/vehicles/{vehicleId}", firstVehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Unassigned"));
        mockMvc.perform(get("/api/drivers/{driverId}", movingDriverId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedVehicleId").value(secondVehicleId));
        mockMvc.perform(get("/api/drivers/{driverId}", displacedDriverId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedVehicleId").value(nullValue()));
    }

    @Test
    void createsDriverWithoutDocuments() throws Exception {
        mockMvc.perform(requestForLicense("DL-NO-DOCS"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("John Smith"))
                .andExpect(jsonPath("$.licenseNumber").value("DL-NO-DOCS"))
                .andExpect(jsonPath("$.documents").isArray())
                .andExpect(jsonPath("$.documents.length()").value(0));

        assertEquals(1, driverRepository.count());
    }

    @Test
    void createsDriverWithOneDocumentAndReturnsMetadata() throws Exception {
        when(documentStorageService.store(any(MultipartFile.class))).thenAnswer(invocation -> {
            MultipartFile file = invocation.getArgument(0);
            return new FileStorageService.StoredFile(
                    UUID.randomUUID() + ".pdf", file.getOriginalFilename(), "application/pdf", file.getSize());
        });

        mockMvc.perform(requestForLicense("DL-ONE-DOC", pdf("license.pdf")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documents.length()").value(1))
                .andExpect(jsonPath("$.documents[0].originalFilename").value("license.pdf"))
                .andExpect(jsonPath("$.documents[0].contentType").value("application/pdf"))
                .andExpect(jsonPath("$.documents[0].size").value(16))
                .andExpect(jsonPath("$.documents[0].uploadedAt").isNotEmpty())
                .andExpect(jsonPath("$.documents[0].storageKey").doesNotExist());

        assertEquals(1, documentRepository.count());
    }

    @Test
    void retrievesDriverProfileAndDocumentMetadata() throws Exception {
        when(documentStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        "stored-license.pdf", "license.pdf", "application/pdf", 16));

        MvcResult created = mockMvc.perform(requestForLicense("DL-GET-DETAILS", pdf("license.pdf")))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode createdResponse = objectMapper.readTree(created.getResponse().getContentAsString());
        long driverId = createdResponse.path("id").asLong();
        long documentId = createdResponse.path("documents").get(0).path("id").asLong();

        mockMvc.perform(get("/api/drivers/{driverId}", driverId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(driverId))
                .andExpect(jsonPath("$.fullName").value("John Smith"))
                .andExpect(jsonPath("$.documents.length()").value(1))
                .andExpect(jsonPath("$.documents[0].id").value(documentId))
                .andExpect(jsonPath("$.documents[0].originalFilename").value("license.pdf"))
                .andExpect(jsonPath("$.documents[0].contentType").value("application/pdf"))
                .andExpect(jsonPath("$.documents[0].downloadUrl")
                        .value("/api/drivers/" + driverId + "/documents/" + documentId));
    }

    @Test
    void listsDriverProfilesWithDocumentMetadata() throws Exception {
        when(documentStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        "stored-listing.pdf", "listing.pdf", "application/pdf", 16));
        mockMvc.perform(requestForLicense("DL-LIST-DETAILS", pdf("listing.pdf")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/drivers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].licenseNumber").value("DL-LIST-DETAILS"))
                .andExpect(jsonPath("$[0].documents.length()").value(1))
                .andExpect(jsonPath("$[0].documents[0].originalFilename").value("listing.pdf"));
    }

    @Test
    void addsDocumentsToExistingDriver() throws Exception {
        when(documentStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        "stored-registration.pdf", "registration.pdf", "application/pdf", 16));

        MvcResult created = mockMvc.perform(requestForLicense("DL-ADD-DOC"))
                .andExpect(status().isCreated())
                .andReturn();
        long driverId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("id").asLong();

        MvcResult attached = mockMvc.perform(multipart("/api/drivers/{driverId}/documents", driverId)
                        .file(pdf("registration.pdf")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(driverId))
                .andExpect(jsonPath("$.documents.length()").value(1))
                .andExpect(jsonPath("$.documents[0].originalFilename").value("registration.pdf"))
                .andReturn();

        JsonNode response = objectMapper.readTree(attached.getResponse().getContentAsString());
        long documentId = response.path("documents").get(0).path("id").asLong();
        assertEquals("/api/drivers/" + driverId + "/documents/" + documentId,
                response.path("documents").get(0).path("downloadUrl").asText());

        assertEquals(1, documentRepository.count());
    }

    @Test
    void returnsNotFoundForMissingDriverProfile() throws Exception {
        mockMvc.perform(get("/api/drivers/{driverId}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    void displaysDriverDocumentInlineAndRequiresDocumentToBelongToDriver() throws Exception {
        byte[] contents = "%PDF-1.7\nsample".getBytes(StandardCharsets.US_ASCII);
        when(documentStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        "stored-license.pdf", "license.pdf", "application/pdf", contents.length));
        when(documentStorageService.load("stored-license.pdf")).thenReturn(contents);

        MvcResult created = mockMvc.perform(requestForLicense("DL-DISPLAY", pdf("license.pdf")))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode driverResponse = objectMapper.readTree(created.getResponse().getContentAsString());
        long driverId = driverResponse.path("id").asLong();
        long documentId = driverResponse.path("documents").get(0).path("id").asLong();

        mockMvc.perform(get("/api/drivers/{driverId}/documents/{documentId}", driverId, documentId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("inline")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().bytes(contents));

        MvcResult otherDriver = mockMvc.perform(requestForLicense("DL-OTHER-DRIVER"))
                .andExpect(status().isCreated())
                .andReturn();
        long otherDriverId = objectMapper.readTree(otherDriver.getResponse().getContentAsString())
                .path("id").asLong();

        mockMvc.perform(get("/api/drivers/{driverId}/documents/{documentId}", otherDriverId, documentId))
                .andExpect(status().isNotFound());

        verify(documentStorageService).load("stored-license.pdf");
    }

    @Test
    void deletesOnlyOwnedDriverDocumentAndStoredFile() throws Exception {
        byte[] contents = "%PDF-1.7\nsample".getBytes(StandardCharsets.US_ASCII);
        when(documentStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        "stored-delete-license.pdf", "license.pdf", "application/pdf", contents.length));
        JsonNode created = objectMapper.readTree(mockMvc.perform(
                        requestForLicense("DL-DELETE-DOC", pdf("license.pdf")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        long driverId = created.path("id").asLong();
        long documentId = created.path("documents").get(0).path("id").asLong();
        when(documentStorageService.load("stored-delete-license.pdf")).thenReturn(contents);

        long otherDriverId = objectMapper.readTree(mockMvc.perform(
                        requestForLicense("DL-OTHER-DOC-OWNER"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).path("id").asLong();
        mockMvc.perform(delete("/api/drivers/{driverId}/documents/{documentId}",
                        otherDriverId, documentId))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/drivers/{driverId}/documents/{documentId}",
                        driverId, documentId))
                .andExpect(status().isNoContent());

        verify(documentStorageService).delete("stored-delete-license.pdf");
        assertEquals(0, documentRepository.count());
    }

    @Test
    void deletesDriverMetadataWhenStorageObjectIsAlreadyMissing() throws Exception {
        when(documentStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        "missing-driver-object.pdf", "license.pdf", "application/pdf", 16));
        JsonNode created = objectMapper.readTree(mockMvc.perform(
                        requestForLicense("DL-MISSING-OBJECT", pdf("license.pdf")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        long driverId = created.path("id").asLong();
        long documentId = created.path("documents").get(0).path("id").asLong();
        when(documentStorageService.load("missing-driver-object.pdf"))
                .thenThrow(new NoSuchFileException("missing-driver-object.pdf"));

        mockMvc.perform(delete("/api/drivers/{driverId}/documents/{documentId}",
                        driverId, documentId))
                .andExpect(status().isNoContent());

        assertEquals(0, documentRepository.count());
        verify(documentStorageService, never()).delete("missing-driver-object.pdf");
    }

    @Test
    void deletesDriverProfileDocumentsAndUnassignsItsVehicle() throws Exception {
        byte[] contents = "%PDF-1.7\nsample".getBytes(StandardCharsets.US_ASCII);
        String storageKey = "stored-driver-profile-delete.pdf";
        when(documentStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        storageKey, "license.pdf", "application/pdf", contents.length));
        long vehicleId = createVehicle("DELETE-DRIVER-VEHICLE");
        JsonNode created = objectMapper.readTree(mockMvc.perform(requestWithJson(
                        validDriver("Driver to delete", "DL-DELETE-PROFILE", vehicleId),
                        pdf("license.pdf")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        long driverId = created.path("id").asLong();
        when(documentStorageService.load(storageKey)).thenReturn(contents);

        mockMvc.perform(delete("/api/drivers/{driverId}", driverId))
                .andExpect(status().isNoContent());

        verify(documentStorageService).delete(storageKey);
        assertEquals(0, documentRepository.count());
        mockMvc.perform(get("/api/vehicles/{vehicleId}", vehicleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedDriver").value("Unassigned"))
                .andExpect(jsonPath("$.assignedDriverId").value(nullValue()));
        mockMvc.perform(get("/api/drivers/{driverId}", driverId))
                .andExpect(status().isNotFound());
    }

    @Test
    void rollsBackDriverDocumentMetadataWhenStoredFileDeletionFails() throws Exception {
        byte[] contents = "%PDF-1.7\nsample".getBytes(StandardCharsets.US_ASCII);
        when(documentStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        "stored-delete-failure.pdf", "license.pdf", "application/pdf", contents.length));
        JsonNode created = objectMapper.readTree(mockMvc.perform(
                        requestForLicense("DL-DELETE-ROLLBACK", pdf("license.pdf")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        long driverId = created.path("id").asLong();
        long documentId = created.path("documents").get(0).path("id").asLong();
        when(documentStorageService.load("stored-delete-failure.pdf")).thenReturn(contents);
        doThrow(new IOException("storage unavailable"))
                .when(documentStorageService).delete("stored-delete-failure.pdf");

        mockMvc.perform(delete("/api/drivers/{driverId}/documents/{documentId}",
                        driverId, documentId))
                .andExpect(status().isInternalServerError());

        assertEquals(1, documentRepository.count());
        verify(documentStorageService).restore("stored-delete-failure.pdf", contents);
    }

    @Test
    void createsDriverWithMultipleDocumentsUnderSameMultipartName() throws Exception {
        when(documentStorageService.store(any(MultipartFile.class))).thenAnswer(invocation -> {
            MultipartFile file = invocation.getArgument(0);
            String extension = file.getOriginalFilename().endsWith(".png") ? ".png" : ".pdf";
            String contentType = extension.equals(".png") ? "image/png" : "application/pdf";
            return new FileStorageService.StoredFile(
                    UUID.randomUUID() + extension, file.getOriginalFilename(), contentType, file.getSize());
        });

        mockMvc.perform(requestForLicense("DL-MULTI-DOC",
                        pdf("license.pdf"),
                        new MockMultipartFile("documents", "photo.png", "image/png",
                                new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10})))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documents.length()").value(2))
                .andExpect(jsonPath("$.documents[0].originalFilename").value("license.pdf"))
                .andExpect(jsonPath("$.documents[1].originalFilename").value("photo.png"));

        assertEquals(2, documentRepository.count());
    }

    @Test
    void rejectsInvalidDriverInformation() throws Exception {
        String invalidDriver = validDriver("DL-INVALID").replace("\"fullName\":\"John Smith\"", "\"fullName\":\" \"");

        mockMvc.perform(requestWithJson(invalidDriver))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fullName").exists());

        assertEquals(0, driverRepository.count());
    }

    @Test
    void rejectsDuplicateLicenseNumber() throws Exception {
        mockMvc.perform(requestForLicense("DL-DUPLICATE")).andExpect(status().isCreated());

        mockMvc.perform(requestForLicense("DL-DUPLICATE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.licenseNumber").value("DL-DUPLICATE"));

        assertEquals(1, driverRepository.count());
    }

    @Test
    void rejectsUnsupportedFileFormat() throws Exception {
        doThrow(new InvalidUploadedFileException("Unsupported or mismatched document format"))
                .when(documentStorageService).store(any(MultipartFile.class));

        mockMvc.perform(requestForLicense("DL-BAD-FILE",
                        new MockMultipartFile("documents", "script.exe", "application/octet-stream",
                                "not a document".getBytes(StandardCharsets.UTF_8))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid File"));

        assertEquals(0, driverRepository.count());
    }

    @Test
    void rejectsFilesOverTheConfiguredLimit() throws Exception {
        doThrow(new FileTooLargeException(10))
                .when(documentStorageService).store(any(MultipartFile.class));

        mockMvc.perform(requestForLicense("DL-TOO-LARGE", pdf("large.pdf")))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.error").value("Payload Too Large"));

        assertEquals(0, driverRepository.count());
    }

    @Test
    void returnsServerErrorAndRollsBackWhenStorageFails() throws Exception {
        doThrow(new FileStorageException("Unable to store uploaded document", new IllegalStateException()))
                .when(documentStorageService).store(any(MultipartFile.class));

        mockMvc.perform(requestForLicense("DL-STORAGE-FAIL", pdf("license.pdf")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("File Storage Error"));

        assertEquals(0, driverRepository.count());
        assertEquals(0, documentRepository.count());
    }

    @Test
    void returnsConsistentServerErrorForUnexpectedFailures() throws Exception {
        doThrow(new IllegalStateException("unexpected"))
                .when(documentStorageService).store(any(MultipartFile.class));

        mockMvc.perform(requestForLicense("DL-UNEXPECTED", pdf("license.pdf")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));

        assertEquals(0, driverRepository.count());
    }

    @Test
    void compensatesPreviouslyUploadedFilesWhenLaterUploadFails() throws Exception {
        String firstObjectKey = UUID.randomUUID() + ".pdf";
        when(documentStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        firstObjectKey, "first.pdf", "application/pdf", 15))
                .thenThrow(new FileStorageException("Unable to store uploaded document", new IllegalStateException()));

        mockMvc.perform(requestForLicense("DL-COMPENSATE", pdf("first.pdf"), pdf("second.pdf")))
                .andExpect(status().isInternalServerError());

        verify(documentStorageService).delete(firstObjectKey);
        assertEquals(0, driverRepository.count());
        assertEquals(0, documentRepository.count());
    }

    private MockMultipartHttpServletRequestBuilder requestForLicense(
            String licenseNumber,
            MockMultipartFile... files
    ) throws Exception {
        return requestWithJson(validDriver(licenseNumber), files);
    }

    private MockMultipartHttpServletRequestBuilder requestWithJson(
            String driverJson,
            MockMultipartFile... files
    ) throws Exception {
        MockMultipartFile driver = new MockMultipartFile(
                "driver", "driver.json", MediaType.APPLICATION_JSON_VALUE,
                driverJson.getBytes(StandardCharsets.UTF_8));
        MockMultipartHttpServletRequestBuilder request = multipart("/api/drivers").file(driver);
        for (MockMultipartFile file : files) {
            request.file(file);
        }
        return request;
    }

    private String validDriver(String licenseNumber) {
        return validDriver("John Smith", licenseNumber, null);
    }

    private String validDriver(String fullName, String licenseNumber, Long assignedVehicleId) {
        return "{\"fullName\":\"" + fullName + "\","
                + "\"licenseNumber\":\"" + licenseNumber + "\","
                + "\"licenseClass\":\"B\","
                + "\"licenseExpiryDate\":\"2030-12-31\","
                + "\"phone\":\"01700000000\","
                + "\"email\":\"john@example.com\","
                + "\"department\":\"Operations\","
                + "\"status\":\"ACTIVE\","
                + "\"assignedVehicleId\":" + assignedVehicleId + ","
                + "\"assignedVehiclePlate\":null,"
                + "\"assignedVehicleName\":null,"
                + "\"yearsExperience\":5,"
                + "\"notes\":\"Experienced commercial driver\"}";
    }

    private long createDriver(String fullName, String licenseNumber, Long vehicleId) throws Exception {
        MvcResult result = mockMvc.perform(requestWithJson(validDriver(fullName, licenseNumber, vehicleId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("id").asLong();
    }

    private MockHttpServletRequestBuilder driverUpdateRequest(
            long driverId,
            String driverJson
    ) throws Exception {
        MockMultipartFile driver = new MockMultipartFile(
                "driver",
                "driver.json",
                MediaType.APPLICATION_JSON_VALUE,
                driverJson.getBytes(StandardCharsets.UTF_8));
        return multipart("/api/drivers/{driverId}", driverId)
                .file(driver)
                .with(request -> {
                    request.setMethod("PUT");
                    return request;
                });
    }

    private long createVehicle(String vehicleNumber) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                vehicleRequest(vehicleNumber, "Unassigned", null))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("id").asLong();
    }

    private VehicleRequest vehicleRequest(
            String vehicleNumber,
            String assignedDriver,
            Long assignedDriverId
    ) {
        VehicleRequest request = new VehicleRequest(
                vehicleNumber,
                "Test Fleet",
                "VAN",
                "Ford",
                "Transit",
                "ACTIVE");
        request.setVin("VIN" + vehicleNumber.replace("-", ""));
        request.setYear(2024);
        request.setFuelType("DIESEL");
        request.setMileage(1200);
        request.setAssignedDriver(assignedDriver);
        request.setAssignedDriverId(assignedDriverId);
        request.setDepartment("Operations");
        request.setLastServiceDate(LocalDate.of(2025, 1, 1));
        return request;
    }

    private MockMultipartFile pdf(String filename) {
        return new MockMultipartFile("documents", filename, "application/pdf",
                "%PDF-1.7\npayload".getBytes(StandardCharsets.US_ASCII));
    }
}
