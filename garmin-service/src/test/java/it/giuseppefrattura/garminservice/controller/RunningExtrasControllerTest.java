package it.giuseppefrattura.garminservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import it.giuseppefrattura.garminservice.model.RunningShoe;
import it.giuseppefrattura.garminservice.service.RunningExtrasService;
import it.giuseppefrattura.garminservice.service.RunningExtrasService.RunningResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RunningExtrasControllerTest {

    private RunningExtrasService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(RunningExtrasService.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        mockMvc = MockMvcBuilders.standaloneSetup(new RunningExtrasController(service))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();
    }

    @Test
    void runningExtrasEndpointsWorkAndMapErrors() throws Exception {
        doReturn(Map.of("shoes", List.of(), "goals", List.of())).when(service).getOverview();
        mockMvc.perform(get("/api/running/extras/overview"))
                .andExpect(status().isOk());

        RunningShoe shoe = new RunningShoe();
        shoe.setId(3L);
        shoe.setName("Vaporfly 3");
        doReturn(shoe).when(service).createShoe(any());
        mockMvc.perform(post("/api/running/extras/shoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Vaporfly 3\",\"maxKm\":400}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Vaporfly 3"));

        doThrow(new RunningResourceNotFoundException("Not found")).when(service).deleteShoe(eq(99L));
        mockMvc.perform(delete("/api/running/extras/shoes/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"));

        doThrow(new IllegalArgumentException("Bad VO2")).when(service).addVo2Log(any());
        mockMvc.perform(post("/api/running/extras/vo2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vo2Max\":2}"))
                .andExpect(status().isBadRequest());
    }
}
