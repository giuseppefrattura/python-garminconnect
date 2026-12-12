package it.giuseppefrattura.garminservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import it.giuseppefrattura.garminservice.dto.FoodSearchResultDto;
import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import it.giuseppefrattura.garminservice.model.NutritionGoal;
import it.giuseppefrattura.garminservice.service.NutritionDiaryService;
import it.giuseppefrattura.garminservice.service.NutritionDiaryService.NutritionEntryNotFoundException;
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
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NutritionDiaryControllerTest {

    private NutritionDiaryService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(NutritionDiaryService.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        mockMvc = MockMvcBuilders.standaloneSetup(new NutritionDiaryController(service))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();
    }

    @Test
    void dailyAndTrendReturnOk() throws Exception {
        doReturn(Map.of("date", "2026-12-11", "entries", List.of()))
                .when(service).getDailySummary(any());
        doReturn(List.of(Map.of("date", "2026-12-11", "caloriesKcal", 1500)))
                .when(service).getDailyTrend(14);

        mockMvc.perform(get("/api/nutrition/daily").param("date", "2026-12-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-12-11"));

        mockMvc.perform(get("/api/nutrition/trend").param("days", "14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].caloriesKcal").value(1500));
    }

    @Test
    void entryCrudAndValidation() throws Exception {
        FoodLogEntry saved = new FoodLogEntry();
        saved.setId(5L);
        saved.setFoodName("Avena");
        saved.setEntryDate(LocalDate.of(2026, 12, 11));
        saved.setCaloriesKcal(new BigDecimal("300"));
        doReturn(saved).when(service).addEntry(any());

        String payload = """
                {
                  "entryDate": "2026-12-11",
                  "mealType": "BREAKFAST",
                  "foodName": "Avena",
                  "servingGrams": 80,
                  "caloriesKcal": 300
                }
                """;

        mockMvc.perform(post("/api/nutrition/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5));

        doThrow(new IllegalArgumentException("Invalid grams")).when(service).addEntry(any());
        mockMvc.perform(post("/api/nutrition/entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));

        doThrow(new NutritionEntryNotFoundException("Not found")).when(service).deleteEntry(99L);
        mockMvc.perform(delete("/api/nutrition/entries/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    void goalsAndOpenFoodFactsEndpointsWork() throws Exception {
        NutritionGoal goal = new NutritionGoal();
        goal.setId(1L);
        goal.setCaloriesKcal(2000);
        doReturn(goal).when(service).saveGoal(any());

        mockMvc.perform(put("/api/nutrition/goals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caloriesKcal\":2000,\"proteinG\":150,\"carbsG\":200,\"fatG\":60}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caloriesKcal").value(2000));

        FoodSearchResultDto item = new FoodSearchResultDto(
                "Yogurt Greco", "Fage", "800123", new BigDecimal("170"),
                new BigDecimal("57"), new BigDecimal("10.3"), new BigDecimal("4.0"),
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("4.0"), new BigDecimal("40"),
                "milk", "OPEN_FOOD_FACTS");
        doReturn(List.of(item)).when(service).searchFoods(eq("yogurt"));
        doReturn(Optional.of(item)).when(service).lookupBarcode("800123");
        doReturn(Optional.empty()).when(service).lookupBarcode("000000");

        mockMvc.perform(get("/api/nutrition/search").param("q", "yogurt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].foodName").value("Yogurt Greco"));

        mockMvc.perform(get("/api/nutrition/barcode/800123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.brand").value("Fage"));

        mockMvc.perform(get("/api/nutrition/barcode/000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"));
    }
}
