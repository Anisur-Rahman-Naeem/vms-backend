package com.datavvy.vms;

import com.datavvy.vms.repository.AppUserRepository;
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

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:authentication_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "vms.security.enabled=true"
})
@AutoConfigureMockMvc
class AuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private DriverDocumentRepository driverDocumentRepository;

    @Autowired
    private DriverRepository driverRepository;

    @Autowired
    private MaintenanceRecordRepository maintenanceRecordRepository;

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
        appUserRepository.deleteAll();
    }

    @Test
    void signUpSignInAndRequireJwtForApplicationApis() throws Exception {
        MvcResult signupResult = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Taylor Admin",
                                "email", "Taylor@example.com",
                                "password", "secure-pass-123"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Taylor Admin"))
                .andExpect(jsonPath("$.email").value("taylor@example.com"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();

        JsonNode signup = objectMapper.readTree(signupResult.getResponse().getContentAsString());
        assertNotEquals(
                "secure-pass-123",
                appUserRepository.findByEmail("taylor@example.com").orElseThrow().getPasswordHash()
        );
        org.junit.jupiter.api.Assertions.assertTrue(signup.get("id").isNumber());

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Duplicate Account",
                                "email", "TAYLOR@example.com",
                                "password", "secure-pass-123"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An account with this email already exists"));

        mockMvc.perform(post("/api/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "taylor@example.com",
                                "password", "incorrect-password"
                        ))))
                .andExpect(status().isUnauthorized());

        MvcResult signinResult = mockMvc.perform(post("/api/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "TAYLOR@example.com",
                                "password", "secure-pass-123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("taylor@example.com"))
                .andReturn();

        String token = objectMapper.readTree(signinResult.getResponse().getContentAsString())
                .get("token").asText();

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/vehicles"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Taylor Admin"));
        mockMvc.perform(get("/api/vehicles").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }
}
