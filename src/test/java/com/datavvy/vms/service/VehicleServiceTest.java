package com.datavvy.vms.service;

import com.datavvy.vms.dto.VehicleRequest;
import com.datavvy.vms.dto.VehicleResponse;
import com.datavvy.vms.entity.Vehicle;
import com.datavvy.vms.entity.VehicleDocument;
import com.datavvy.vms.exception.DuplicateVehicleNumberException;
import com.datavvy.vms.repository.DriverRepository;
import com.datavvy.vms.repository.VehicleDocumentRepository;
import com.datavvy.vms.repository.VehicleRepository;
import com.datavvy.vms.service.FileStorageService;
import com.datavvy.vms.service.impl.VehicleServiceImpl;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private VehicleDocumentRepository documentRepository;

    @Mock
    private DriverRepository driverRepository;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private Validator validator;

    @Mock
    private PlatformTransactionManager transactionManager;

    @InjectMocks
    private VehicleServiceImpl vehicleService;

    private VehicleRequest sampleRequest;

    @BeforeEach
    void setUp() {
        sampleRequest = new VehicleRequest(
                "DHK-METRO-GA-11-2233",
                "Apex Logistics",
                "Truck",
                "Volvo",
                "FH16",
                "ACTIVE"
        );
        sampleRequest.setVin("1FTFW1ED4NFC12341");
        sampleRequest.setYear(2024);
        sampleRequest.setFuelType("DIESEL");
        sampleRequest.setMileage(12000);
        sampleRequest.setAssignedDriver("Unassigned");
        sampleRequest.setDepartment("Operations");
        sampleRequest.setLastServiceDate(LocalDate.of(2025, 1, 15));

        when(validator.validate(any(VehicleRequest.class))).thenReturn(Set.of());
        lenient().when(documentRepository.findAllByVehicle_IdOrderByIdAsc(anyLong())).thenReturn(List.of());
    }

    @Test
    @DisplayName("createVehicle persists all request fields and canonicalizes enum values")
    void createVehicle_success_whenVehicleNumberAndVinAreUnique() {
        when(vehicleRepository.saveAndFlush(any(Vehicle.class))).thenAnswer(invocation -> {
            Vehicle vehicle = invocation.getArgument(0);
            vehicle.setId(1L);
            return vehicle;
        });

        VehicleResponse response = vehicleService.createVehicle(sampleRequest);

        assertNotNull(response);
        assertEquals(1L, response.getId());
        assertEquals("DHK-METRO-GA-11-2233", response.getVehicleNumber());
        assertEquals("Apex Logistics", response.getCompany());
        assertEquals("TRUCK", response.getType());
        assertEquals("Volvo", response.getBrand());
        assertEquals("ACTIVE", response.getStatus());
        assertEquals("1FTFW1ED4NFC12341", response.getVin());
        assertEquals(2024, response.getYear());
        assertEquals("DIESEL", response.getFuelType());
        assertEquals(12000, response.getMileage());
        assertEquals("Unassigned", response.getAssignedDriver());
        assertEquals("Operations", response.getDepartment());
        assertEquals(LocalDate.of(2025, 1, 15), response.getLastServiceDate());

        verify(vehicleRepository).saveAndFlush(any(Vehicle.class));
    }

    @Test
    @DisplayName("createVehicle throws conflict when vehicle number already exists")
    void createVehicle_throwsDuplicateVehicleNumber_whenNumberExists() {
        Vehicle existing = new Vehicle(1L, "DHK-METRO-GA-11-2233",
                "Apex Logistics", "TRUCK", "Volvo", "FH16", "ACTIVE");
        when(vehicleRepository.findByVehicleNumber("DHK-METRO-GA-11-2233"))
                .thenReturn(Optional.of(existing));

        DuplicateVehicleNumberException exception = assertThrows(
                DuplicateVehicleNumberException.class,
                () -> vehicleService.createVehicle(sampleRequest)
        );

        assertEquals("Vehicle with number 'DHK-METRO-GA-11-2233' already exists", exception.getMessage());
        verify(vehicleRepository, never()).saveAndFlush(any(Vehicle.class));
    }

    @Test
    @DisplayName("updateVehicle rejects a number owned by another vehicle")
    void updateVehicle_throwsDuplicateVehicleNumber_whenNewNumberBelongsToAnother() {
        Vehicle existing = new Vehicle(1L, "OLD-NUM-001",
                "Apex Logistics", "TRUCK", "Volvo", "FH16", "ACTIVE");
        Vehicle other = new Vehicle(2L, "DHK-METRO-GA-11-2233",
                "Other Company", "TRUCK", "Volvo", "FH16", "ACTIVE");
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(vehicleRepository.findByVehicleNumber("DHK-METRO-GA-11-2233"))
                .thenReturn(Optional.of(other));

        assertThrows(
                DuplicateVehicleNumberException.class,
                () -> vehicleService.updateVehicle(1L, sampleRequest)
        );

        verify(vehicleRepository, never()).saveAndFlush(any(Vehicle.class));
    }

    @Test
    @DisplayName("updateVehicle permits keeping its own plate and VIN")
    void updateVehicle_succeeds_whenKeepingSameIdentifiers() {
        Vehicle existing = new Vehicle(1L, "DHK-METRO-GA-11-2233",
                "Old Company", "TRUCK", "Volvo", "FH16", "MAINTENANCE");
        existing.setVin("1FTFW1ED4NFC12341");
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(vehicleRepository.findByVehicleNumber("DHK-METRO-GA-11-2233"))
                .thenReturn(Optional.of(existing));
        when(vehicleRepository.findByVinIgnoreCase("1FTFW1ED4NFC12341"))
                .thenReturn(Optional.of(existing));
        when(vehicleRepository.saveAndFlush(any(Vehicle.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        VehicleResponse response = vehicleService.updateVehicle(1L, sampleRequest);

        assertNotNull(response);
        assertEquals("DHK-METRO-GA-11-2233", response.getVehicleNumber());
        assertEquals("Apex Logistics", response.getCompany());
        verify(vehicleRepository).saveAndFlush(existing);
    }

    @Test
    @DisplayName("createVehicle removes uploaded files when document metadata persistence fails")
    void createVehicle_compensatesUpload_whenDatabaseSaveFails() throws Exception {
        when(vehicleRepository.saveAndFlush(any(Vehicle.class))).thenAnswer(invocation -> {
            Vehicle vehicle = invocation.getArgument(0);
            vehicle.setId(8L);
            return vehicle;
        });
        when(fileStorageService.store(any())).thenReturn(new FileStorageService.StoredFile(
                "vehicle-document.pdf", "registration.pdf", "application/pdf", 16));
        doThrow(new DataIntegrityViolationException("metadata persistence failed"))
                .when(documentRepository).saveAndFlush(any(VehicleDocument.class));
        MockMultipartFile file = new MockMultipartFile(
                "documents", "registration.pdf", "application/pdf",
                "%PDF-1.7\npayload".getBytes(StandardCharsets.US_ASCII));

        assertThrows(DataIntegrityViolationException.class,
                () -> vehicleService.createVehicle(sampleRequest, List.of(file)));

        verify(fileStorageService).delete("vehicle-document.pdf");
    }
}
