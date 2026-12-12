package it.giuseppefrattura.garminservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import it.giuseppefrattura.garminservice.model.Supplement;
import it.giuseppefrattura.garminservice.model.SupplementLog;
import it.giuseppefrattura.garminservice.service.SupplementService;
import it.giuseppefrattura.garminservice.service.SupplementService.SupplementNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SupplementControllerTest {

    private SupplementService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(SupplementService.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        mockMvc = MockMvcBuilders.standaloneSetup(new SupplementController(service))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();
    }

    @Test
    void dailyOverviewAndCatalogCrudWork() throws Exception {
        doReturn(Map.of("date", "2026-12-11", "supplements", List.of(), "logs", List.of()))
                .when(service).getDailyOverview(any());

        mockMvc.perform(get("/api/supplements/daily").param("date", "2026-12-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-12-11"));

        Supplement created = new Supplement();
        created.setId(3L);
        created.setName("Vitamina D3");
        created.setDosageAmount(new BigDecimal("2000"));
        created.setDosageUnit("UI");
        doReturn(created).when(service).createSupplement(any());

        String payload = """
                {
                  "name": "Vitamina D3",
                  "dosageAmount": 2000,
                  "dosageUnit": "UI",
                  "timing": "MORNING",
                  "dailyTargetDoses": 1
                }
                """;

        mockMvc.perform(post("/api/supplements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(3));

        doReturn(created).when(service).updateSupplement(eq(3L), any());
        mockMvc.perform(put("/api/supplements/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Vitamina D3"));

        doThrow(new IllegalArgumentException("Invalid dosage")).when(service).createSupplement(any());
        mockMvc.perform(post("/api/supplements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    void logsAndNotFoundMappingWork() throws Exception {
        SupplementLog log = new SupplementLog();
        log.setId(11L);
        log.setSupplementId(3L);
        log.setLogDate(LocalDate.of(2026, 12, 11));
        doReturn(log).when(service).logIntake(any());

        mockMvc.perform(post("/api/supplements/logs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"supplementId\":3,\"logDate\":\"2026-12-11\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(11));

        doNothing().when(service).deleteLog(11L);
        mockMvc.perform(delete("/api/supplements/logs/11"))
                .andExpect(status().isNoContent());

        doThrow(new SupplementNotFoundException("Not found")).when(service).deleteSupplement(404L);
        mockMvc.perform(delete("/api/supplements/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"));
    }
}
