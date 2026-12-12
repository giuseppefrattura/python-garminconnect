package it.giuseppefrattura.garminservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import it.giuseppefrattura.garminservice.model.BodyMeasurement;
import it.giuseppefrattura.garminservice.service.BodyMeasurementService;
import it.giuseppefrattura.garminservice.service.BodyMeasurementService.DuplicateMeasurementDateException;
import it.giuseppefrattura.garminservice.service.BodyMeasurementService.MeasurementNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BodyMeasurementControllerTest {

    private BodyMeasurementService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(BodyMeasurementService.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        mockMvc = MockMvcBuilders.standaloneSetup(new BodyMeasurementController(service))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();
    }

    @Test
    void getAllReturnsOrderedMeasurements() throws Exception {
        BodyMeasurement entry = new BodyMeasurement();
        entry.setId(1L);
        entry.setMeasurementDate(LocalDate.of(2026, 12, 10));
        entry.setArmCm(new BigDecimal("31.0"));
        when(service.getAllOrderedByDate()).thenReturn(List.of(entry));

        mockMvc.perform(get("/api/measurements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].armCm").value(31.0));
    }

    @Test
    void createReturns201AndMapsValidationOrConflictErrors() throws Exception {
        BodyMeasurement saved = new BodyMeasurement();
        saved.setId(2L);
        saved.setMeasurementDate(LocalDate.of(2026, 12, 10));
        saved.setChestCm(new BigDecimal("94.0"));
        doReturn(saved).when(service).create(any());

        String payload = """
                {
                  "measurementDate": "2026-12-10",
                  "chestCm": 94.0
                }
                """;

        mockMvc.perform(post("/api/measurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(2));

        doThrow(new IllegalArgumentException("Invalid chest measurement")).when(service).create(any());
        mockMvc.perform(post("/api/measurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));

        doThrow(new DuplicateMeasurementDateException("Duplicate date")).when(service).create(any());
        mockMvc.perform(post("/api/measurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    void updateReturns200Or404() throws Exception {
        BodyMeasurement updated = new BodyMeasurement();
        updated.setId(7L);
        updated.setMeasurementDate(LocalDate.of(2026, 12, 10));
        updated.setWeightKg(new BigDecimal("75.000"));
        when(service.update(eq(7L), any())).thenReturn(updated);

        String payload = """
                {
                  "measurementDate": "2026-12-10",
                  "weightKg": 75.000
                }
                """;

        mockMvc.perform(put("/api/measurements/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weightKg").value(75.0));

        when(service.update(eq(99L), any())).thenThrow(new MeasurementNotFoundException("Not found"));
        mockMvc.perform(put("/api/measurements/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    void deleteReturns204Or404() throws Exception {
        doNothing().when(service).delete(3L);
        mockMvc.perform(delete("/api/measurements/3"))
                .andExpect(status().isNoContent());

        doThrow(new MeasurementNotFoundException("Not found")).when(service).delete(404L);
        mockMvc.perform(delete("/api/measurements/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"));
    }
}
