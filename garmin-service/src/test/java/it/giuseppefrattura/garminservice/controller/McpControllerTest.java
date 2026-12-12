package it.giuseppefrattura.garminservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.giuseppefrattura.garminservice.service.McpServerService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class McpControllerTest {

    @Test
    void infoAndRpcWorkAndRespectDisabledFlag() throws Exception {
        McpServerService service = mock(McpServerService.class);
        doReturn(List.of(Map.of("name", "get_nutrition_daily"))).when(service).listTools();
        doReturn(Map.of("jsonrpc", "2.0", "id", 1, "result", Map.of())).when(service).handleRpc(any());

        MockMvc enabledMvc = MockMvcBuilders.standaloneSetup(new McpController(service, true))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(new ObjectMapper()))
                .build();

        enabledMvc.perform(get("/api/mcp/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));

        enabledMvc.perform(post("/api/mcp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jsonrpc").value("2.0"));

        MockMvc disabledMvc = MockMvcBuilders.standaloneSetup(new McpController(service, false))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(new ObjectMapper()))
                .build();

        disabledMvc.perform(post("/api/mcp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}"))
                .andExpect(status().isServiceUnavailable());
    }
}
