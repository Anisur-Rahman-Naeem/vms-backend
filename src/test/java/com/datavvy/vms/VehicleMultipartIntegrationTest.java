package com.datavvy.vms;

import com.datavvy.vms.dto.VehicleRequest;
import com.datavvy.vms.entity.Vehicle;
import com.datavvy.vms.repository.VehicleDocumentRepository;
import com.datavvy.vms.repository.VehicleRepository;
import com.datavvy.vms.service.FileStorageService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:vehicle_multipart_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "vms.file-storage.directory=${java.io.tmpdir}/vms-multipart-vehicle-test-storage"
})
@AutoConfigureMockMvc
class VehicleMultipartIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private VehicleDocumentRepository documentRepository;

    @MockBean
    private FileStorageService fileStorageService;

    private final AtomicInteger storedFileSequence = new AtomicInteger();

    @BeforeEach
    void cleanUp() {
        documentRepository.deleteAll();
        vehicleRepository.deleteAll();
        reset(fileStorageService);
        storedFileSequence.set(0);
    }

    @Test
    void createsVehicleWithoutDocumentsAndPersistsFlutterFields() throws Exception {
        VehicleRequest request = vehicle("PLATE-NO-DOC", "1FTFW1ED4NFC12341",
                "RETIRED", "ELECTRIC_TRUCK", "ELECTRIC");
        request.setAssignedDriver("Marcus Vance");
        mockMvc.perform(vehicleRequest(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vehicleNumber").value("PLATE-NO-DOC"))
                .andExpect(jsonPath("$.vin").value("1FTFW1ED4NFC12341"))
                .andExpect(jsonPath("$.brand").value("Ford"))
                .andExpect(jsonPath("$.model").value("Transit"))
                .andExpect(jsonPath("$.type").value("ELECTRIC_TRUCK"))
                .andExpect(jsonPath("$.status").value("RETIRED"))
                .andExpect(jsonPath("$.fuelType").value("ELECTRIC"))
                .andExpect(jsonPath("$.year").value(2024))
                .andExpect(jsonPath("$.mileage").value(25000))
                .andExpect(jsonPath("$.company").value("Operations"))
                .andExpect(jsonPath("$.department").value("Operations"))
                .andExpect(jsonPath("$.assignedDriver").value("Marcus Vance"))
                .andExpect(jsonPath("$.lastServiceDate").value("2025-01-15"))
                .andExpect(jsonPath("$.notes").value(""))
                .andExpect(jsonPath("$.documents.length()").value(0));

        Vehicle persisted = vehicleRepository.findByVehicleNumber("PLATE-NO-DOC").orElseThrow();
        assertEquals(2024, persisted.getYear());
        assertEquals(25000, persisted.getMileage());
        assertEquals(LocalDate.of(2025, 1, 15), persisted.getLastServiceDate());
    }

    @Test
    void createsVehicleWithOneAndMultipleDocuments() throws Exception {
        mockStorageUploads();

        JsonNode created = objectMapper.readTree(mockMvc.perform(vehicleRequest(vehicle(
                        "PLATE-MULTI", "1FTFW1ED4NFC12342",
                        "ACTIVE", "SUV", "HYBRID"),
                        pdf("registration.pdf"),
                        png("inspection.png")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documents.length()").value(2))
                .andExpect(jsonPath("$.documents[0].originalFilename").value("registration.pdf"))
                .andExpect(jsonPath("$.documents[0].contentType").value("application/pdf"))
                .andExpect(jsonPath("$.documents[1].originalFilename").value("inspection.png"))
                .andExpect(jsonPath("$.documents[1].contentType").value("image/png"))
                .andExpect(jsonPath("$.documents[0].downloadUrl").exists())
                .andExpect(jsonPath("$.documents[0].storageKey").doesNotExist())
                .andReturn().getResponse().getContentAsString());

        mockMvc.perform(get("/api/vehicles/{id}", created.get("id").asLong()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documents.length()").value(2));

        assertEquals(2, documentRepository.count());
    }

    @Test
    void rejectsInvalidVinAndDuplicateVin() throws Exception {
        mockMvc.perform(vehicleRequest(vehicle("PLATE-SHORT-VIN", "bad",
                        "ACTIVE", "SUV", "PETROL")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.vin").exists());

        mockMvc.perform(vehicleRequest(vehicle("PLATE-VIN-1", "1FTFW1ED4NFC12343",
                        "ACTIVE", "SUV", "PETROL")))
                .andExpect(status().isCreated());

        mockMvc.perform(vehicleRequest(vehicle("PLATE-VIN-2", "1FTFW1ED4NFC12343",
                        "ACTIVE", "SUV", "PETROL")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.vin").value("1FTFW1ED4NFC12343"))
                .andExpect(jsonPath("$.fieldErrors.vin").exists());

        assertEquals(1, vehicleRepository.count());
    }

    @Test
    void rejectsDuplicateVehicleNumber() throws Exception {
        mockMvc.perform(vehicleRequest(vehicle("PLATE-DUP", "1FTFW1ED4NFC12344",
                        "ACTIVE", "VAN", "DIESEL")))
                .andExpect(status().isCreated());

        mockMvc.perform(vehicleRequest(vehicle("PLATE-DUP", "1FTFW1ED4NFC12345",
                        "ACTIVE", "VAN", "DIESEL")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.vehicleNumber").value("PLATE-DUP"));
    }

    @Test
    void reportsUnsupportedMediaTypeWhenVehicleJsonPartIsSentAsBinary() throws Exception {
        MockMultipartFile incorrectlyTypedPart = new MockMultipartFile(
                "vehicle", "vehicle.json", MediaType.APPLICATION_OCTET_STREAM_VALUE,
                objectMapper.writeValueAsBytes(vehicle(
                        "PLATE-BAD-MIME", "1FTFW1ED4NFC12350", "ACTIVE", "SUV", "PETROL")));

        mockMvc.perform(multipart("/api/vehicles").file(incorrectlyTypedPart))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.message").value(
                        "Send multipart requests with the JSON part set to application/json"));
    }

    @Test
    void reportsMissingVehiclePartAsBadRequest() throws Exception {
        MockMultipartFile wrongPart = new MockMultipartFile(
                "driver", "driver.json", MediaType.APPLICATION_JSON_VALUE, "{}".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/vehicles").file(wrongPart))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Required multipart part 'vehicle' is missing"));
    }

    @Test
    void returnsNotFoundForUnavailableSwaggerUiInsteadOfServerError() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void multipartUpdateWithoutFilesPreservesDocumentsAndCanAppendMore() throws Exception {
        mockStorageUploads();
        JsonNode created = objectMapper.readTree(mockMvc.perform(vehicleRequest(
                        vehicle("PLATE-UPDATE", "1FTFW1ED4NFC12346", "ACTIVE", "TRUCK", "DIESEL"),
                        pdf("first.pdf")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        Long id = created.get("id").asLong();

        VehicleRequest update = vehicle(
                "PLATE-UPDATE", "1FTFW1ED4NFC12346", "MAINTENANCE", "TRUCK", "DIESEL");
        update.setNotes("Serviced this month");
        mockMvc.perform(vehicleUpdate(id, update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MAINTENANCE"))
                .andExpect(jsonPath("$.notes").value("Serviced this month"))
                .andExpect(jsonPath("$.documents.length()").value(1));
        assertEquals(1, documentRepository.count());

        mockMvc.perform(vehicleUpdate(id,
                        vehicle("PLATE-UPDATE", "1FTFW1ED4NFC12346", "ACTIVE", "TRUCK", "DIESEL"),
                        png("second.png")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documents.length()").value(2));
        assertEquals(2, documentRepository.count());
    }

    @Test
    void servesAndExplicitlyDeletesOnlyDocumentsBelongingToVehicle() throws Exception {
        mockStorageUploads();
        byte[] fileBytes = pdfBytes();
        JsonNode created = objectMapper.readTree(mockMvc.perform(vehicleRequest(
                        vehicle("PLATE-DOC-OPS", "1FTFW1ED4NFC12347", "ACTIVE", "VAN", "PETROL"),
                        pdf("policy.pdf")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        Long vehicleId = created.get("id").asLong();
        Long documentId = created.path("documents").get(0).path("id").asLong();
        String storageKey = "vehicle-file-1.pdf";
        when(fileStorageService.load(storageKey)).thenReturn(fileBytes);

        mockMvc.perform(get("/api/vehicles/{vehicleId}/documents/{documentId}",
                        vehicleId + 9999, documentId))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/vehicles/{vehicleId}/documents/{documentId}", vehicleId, documentId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(fileBytes));

        mockMvc.perform(delete("/api/vehicles/{vehicleId}/documents/{documentId}", vehicleId, documentId))
                .andExpect(status().isNoContent());
        verify(fileStorageService).delete(storageKey);
        assertEquals(0, documentRepository.count());
    }

    @Test
    void removesVehicleDocumentsAndUnassignsDriversWhenVehicleIsDeleted() throws Exception {
        mockStorageUploads();
        JsonNode created = objectMapper.readTree(mockMvc.perform(vehicleRequest(
                        vehicle("PLATE-DELETE", "1FTFW1ED4NFC12348", "ACTIVE", "VAN", "PETROL"),
                        pdf("policy.pdf")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        Long vehicleId = created.get("id").asLong();
        when(fileStorageService.load("vehicle-file-1.pdf")).thenReturn(pdfBytes());

        mockMvc.perform(delete("/api/vehicles/{id}", vehicleId))
                .andExpect(status().isNoContent());

        assertEquals(0, vehicleRepository.count());
        assertEquals(0, documentRepository.count());
        verify(fileStorageService).delete("vehicle-file-1.pdf");
    }

    @Test
    void deletesVehicleMetadataWhenStorageObjectIsAlreadyMissing() throws Exception {
        when(fileStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        "missing-vehicle-object.pdf", "registration.pdf", "application/pdf", 16));
        JsonNode created = objectMapper.readTree(mockMvc.perform(vehicleRequest(
                        vehicle("PLATE-MISSING-OBJECT", "1FTFW1ED4NFC12350",
                                "ACTIVE", "SUV", "PETROL"),
                        pdf("registration.pdf")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        long vehicleId = created.path("id").asLong();
        long documentId = created.path("documents").get(0).path("id").asLong();
        when(fileStorageService.load("missing-vehicle-object.pdf"))
                .thenThrow(new NoSuchFileException("missing-vehicle-object.pdf"));

        mockMvc.perform(delete("/api/vehicles/{vehicleId}/documents/{documentId}",
                        vehicleId, documentId))
                .andExpect(status().isNoContent());

        assertEquals(0, documentRepository.count());
        verify(fileStorageService, never()).delete("missing-vehicle-object.pdf");
    }

    @Test
    void rollsBackVehicleAndCompensatesEarlierUploadsWhenLaterStorageFails() throws Exception {
        when(fileStorageService.store(any(MultipartFile.class)))
                .thenReturn(new FileStorageService.StoredFile(
                        "first-vehicle-document.pdf", "first.pdf", "application/pdf", 16))
                .thenThrow(new IllegalStateException("storage unavailable"));

        mockMvc.perform(vehicleRequest(vehicle("PLATE-ROLLBACK", "1FTFW1ED4NFC12349",
                        "ACTIVE", "SUV", "PETROL"),
                        pdf("first.pdf"), pdf("second.pdf")))
                .andExpect(status().isInternalServerError());

        verify(fileStorageService).delete("first-vehicle-document.pdf");
        assertEquals(0, vehicleRepository.count());
        assertEquals(0, documentRepository.count());
    }

    private void mockStorageUploads() {
        when(fileStorageService.store(any(MultipartFile.class))).thenAnswer(invocation -> {
            MultipartFile file = invocation.getArgument(0);
            int sequence = storedFileSequence.incrementAndGet();
            boolean isPng = file.getOriginalFilename().toLowerCase().endsWith(".png");
            String extension = isPng ? ".png" : ".pdf";
            String type = isPng ? "image/png" : "application/pdf";
            return new FileStorageService.StoredFile("vehicle-file-" + sequence + extension,
                    file.getOriginalFilename(), type, file.getSize());
        });
    }

    private MockMultipartHttpServletRequestBuilder vehicleRequest(
            VehicleRequest vehicle,
            MockMultipartFile... documents
    ) throws Exception {
        return multipartRequest("/api/vehicles", vehicle, documents);
    }

    private MockHttpServletRequestBuilder vehicleUpdate(
            Long id,
            VehicleRequest vehicle,
            MockMultipartFile... documents
    ) throws Exception {
        return multipartRequest("/api/vehicles/" + id, vehicle, documents).with(request -> {
            request.setMethod("PUT");
            return request;
        });
    }

    private MockMultipartHttpServletRequestBuilder multipartRequest(
            String path,
            VehicleRequest vehicle,
            MockMultipartFile... documents
    ) throws Exception {
        MockMultipartFile jsonPart = new MockMultipartFile(
                "vehicle", "vehicle.json", MediaType.APPLICATION_JSON_VALUE,
                objectMapper.writeValueAsBytes(vehicle));
        MockMultipartHttpServletRequestBuilder request = multipart(path).file(jsonPart);
        for (MockMultipartFile document : documents) {
            request.file(document);
        }
        return request;
    }

    private VehicleRequest vehicle(String number, String vin, String status, String type, String fuelType) {
        VehicleRequest request = new VehicleRequest(number, "Operations", type, "Ford", "Transit", status);
        request.setVin(vin);
        request.setYear(2024);
        request.setFuelType(fuelType);
        request.setMileage(25000);
        request.setAssignedDriver("Unassigned");
        request.setDepartment("Operations");
        request.setLastServiceDate(LocalDate.of(2025, 1, 15));
        request.setNotes("");
        return request;
    }

    private MockMultipartFile pdf(String name) {
        return new MockMultipartFile("documents", name, "application/pdf", pdfBytes());
    }

    private byte[] pdfBytes() {
        return "%PDF-1.7\npayload".getBytes(StandardCharsets.US_ASCII);
    }

    private MockMultipartFile png(String name) {
        return new MockMultipartFile("documents", name, "image/png",
                new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
    }
}
