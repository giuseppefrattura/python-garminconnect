package it.giuseppefrattura.garminservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import it.giuseppefrattura.garminservice.model.MealPlanEntry;
import it.giuseppefrattura.garminservice.model.SavedRecipe;
import it.giuseppefrattura.garminservice.service.NutritionAdvancedService;
import it.giuseppefrattura.garminservice.service.NutritionAdvancedService.NutritionResourceNotFoundException;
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

class NutritionAdvancedControllerTest {

    private NutritionAdvancedService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(NutritionAdvancedService.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        mockMvc = MockMvcBuilders.standaloneSetup(new NutritionAdvancedController(service))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .build();
    }

    @Test
    void recipeEndpointsWorkAndHandleErrors() throws Exception {
        SavedRecipe recipe = new SavedRecipe();
        recipe.setId(4L);
        recipe.setName("Bowl Salmone");
        recipe.setCaloriesKcal(new BigDecimal("610"));

        doReturn(List.of(recipe)).when(service).getAllRecipes();
        mockMvc.perform(get("/api/nutrition/recipes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Bowl Salmone"));

        doReturn(recipe).when(service).createRecipe(any());
        mockMvc.perform(post("/api/nutrition/recipes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bowl Salmone\",\"caloriesKcal\":610}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4));

        FoodLogEntry logged = new FoodLogEntry();
        logged.setId(9L);
        logged.setFoodName("Bowl Salmone");
        doReturn(logged).when(service).logRecipeToDiary(eq(4L), any());
        mockMvc.perform(post("/api/nutrition/recipes/4/log")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"servingsCount\":1.0}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9));

        doThrow(new NutritionResourceNotFoundException("Not found")).when(service).deleteRecipe(404L);
        mockMvc.perform(delete("/api/nutrition/recipes/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    void mealPlanAndAdaptiveTdeeEndpointsWork() throws Exception {
        doReturn(Map.of("totalEntries", 0, "shoppingList", List.of()))
                .when(service).getWeeklyMealPlan();
        mockMvc.perform(get("/api/nutrition/meal-plan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEntries").value(0));

        MealPlanEntry entry = new MealPlanEntry();
        entry.setId(12L);
        entry.setTitle("Pasta Tonno");
        doReturn(entry).when(service).addMealPlanEntry(any());
        mockMvc.perform(post("/api/nutrition/meal-plan")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"MONDAY\",\"mealType\":\"LUNCH\",\"title\":\"Pasta Tonno\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(12));

        doThrow(new IllegalArgumentException("Empty day")).when(service).applyPlanDayToDiary(eq("SUNDAY"), any());
        mockMvc.perform(post("/api/nutrition/meal-plan/SUNDAY/apply"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));

        doReturn(Map.of("hasEnoughData", true, "estimatedTdeeKcal", 2300))
                .when(service).getAdaptiveTdee(28);
        mockMvc.perform(get("/api/nutrition/adaptive-tdee").param("days", "28"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedTdeeKcal").value(2300));
    }
}
