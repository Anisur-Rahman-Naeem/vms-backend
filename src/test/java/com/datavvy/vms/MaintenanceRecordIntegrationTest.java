package com.datavvy.vms;

import com.datavvy.vms.entity.Vehicle;
import com.datavvy.vms.repository.DriverDocumentRepository;
import com.datavvy.vms.repository.DriverRepository;
import com.datavvy.vms.repository.MaintenanceRecordRepository;
import com.datavvy.vms.repository.VehicleDocumentRepository;
import com.datavvy.vms.repository.VehicleRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:maintenance_record_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver"
})
@AutoConfigureMockMvc
class MaintenanceRecordIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MaintenanceRecordRepository maintenanceRecordRepository;

    @Autowired
    private DriverDocumentRepository driverDocumentRepository;

    @Autowired
    private DriverRepository driverRepository;

    @Autowired
    private VehicleDocumentRepository vehicleDocumentRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @BeforeEach
    void cleanUp() {
        maintenanceRecordRepository.deleteAll();
        driverDocumentRepository.deleteAll();
        driverRepository.deleteAll();
        vehicleDocumentRepository.deleteAll();
        vehicleRepository.deleteAll();
    }

    @Test
    void maintenanceCrudPersistsFleetVehicleAndFiltersByStatus() throws Exception {
        Vehicle vehicle = vehicleRepository.saveAndFlush(new Vehicle(
                "MAINT-VEHICLE-1",
                "Test Company",
                "TRUCK",
                "Ford",
                "Transit",
                "ACTIVE"
        ));

        MvcResult createResult = mockMvc.perform(post("/api/maintenance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "vehicleId", vehicle.getId(),
                                "serviceType", "Brake Inspection",
                                "plan", "Inspect and replace worn pads",
                                "dueDate", "2026-12-10",
                                "workshop", "Northside Fleet Service",
                                "notes", "Call before starting"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vehicleId").value(vehicle.getId()))
                .andExpect(jsonPath("$.vehicleName").value("Ford Transit"))
                .andExpect(jsonPath("$.vehiclePlate").value("MAINT-VEHICLE-1"))
                .andExpect(jsonPath("$.serviceType").value("Brake Inspection"))
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long maintenanceId = created.get("id").asLong();

        mockMvc.perform(patch("/api/maintenance/{id}", maintenanceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "IN_PROGRESS",
                                  "notes": "Work has started"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.notes").value("Work has started"))
                .andExpect(jsonPath("$.serviceType").value("Brake Inspection"));

        mockMvc.perform(get("/api/maintenance").param("status", "IN_WORKSHOP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(maintenanceId));

        mockMvc.perform(get("/api/maintenance").param("status", "SCHEDULED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(patch("/api/maintenance/{id}", maintenanceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "serviceType": "Updated Brake Inspection"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceType").value("Updated Brake Inspection"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        mockMvc.perform(delete("/api/maintenance/{id}", maintenanceId))
                .andExpect(status().isNoContent());

        MvcResult listResult = mockMvc.perform(get("/api/maintenance"))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(0, objectMapper.readTree(listResult.getResponse().getContentAsString()).size());
    }
}
