package it.giuseppefrattura.garminservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import it.giuseppefrattura.garminservice.model.StrengthWorkout;
import it.giuseppefrattura.garminservice.service.WorkoutAdvancedService;
import it.giuseppefrattura.garminservice.service.WorkoutAdvancedService.WorkoutResourceNotFoundException;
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
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class WorkoutAdvancedControllerTest {

    private WorkoutAdvancedService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(WorkoutAdvancedService.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        mockMvc = MockMvcBuilders.standaloneSetup(new WorkoutAdvancedController(service))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();
    }

    @Test
    void manualPresetsAndPlatesEndpointsWork() throws Exception {
        StrengthWorkout workout = new StrengthWorkout();
        workout.setId(7L);
        workout.setActivityName("Push");
        doReturn(workout).when(service).logManualWorkout(any());

        mockMvc.perform(post("/api/workouts/advanced/manual")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activityName\":\"Push\",\"sets\":[{\"exerciseName\":\"Bench\",\"reps\":8,\"weightKg\":80}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));

        doReturn(Map.of("achievedKg", 100.0, "perSidePlates", List.of()))
                .when(service).calculatePlates(new BigDecimal("100"));
        mockMvc.perform(get("/api/workouts/advanced/plates/calculate").param("targetKg", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.achievedKg").value(100.0));

        doThrow(new WorkoutResourceNotFoundException("Not found")).when(service).deletePreset(404L);
        mockMvc.perform(delete("/api/workouts/advanced/presets/404"))
                .andExpect(status().isNotFound());
    }
}
