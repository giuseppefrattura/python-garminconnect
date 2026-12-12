package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.dto.LogRecipeRequest;
import it.giuseppefrattura.garminservice.dto.MealPlanEntryRequest;
import it.giuseppefrattura.garminservice.dto.SavedRecipeRequest;
import it.giuseppefrattura.garminservice.model.BodyMeasurement;
import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import it.giuseppefrattura.garminservice.model.MealPlanEntry;
import it.giuseppefrattura.garminservice.model.SavedRecipe;
import it.giuseppefrattura.garminservice.repository.BodyMeasurementRepository;
import it.giuseppefrattura.garminservice.repository.FoodLogEntryRepository;
import it.giuseppefrattura.garminservice.repository.MealPlanEntryRepository;
import it.giuseppefrattura.garminservice.repository.SavedRecipeRepository;
import it.giuseppefrattura.garminservice.service.NutritionAdvancedService.NutritionResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NutritionAdvancedServiceTest {

    private SavedRecipeRepository recipeRepository;
    private MealPlanEntryRepository mealPlanRepository;
    private FoodLogEntryRepository foodLogRepository;
    private BodyMeasurementRepository measurementRepository;
    private BiometricsAnalyticsService biometricsService;
    private NutritionAdvancedService service;

    @BeforeEach
    void setUp() {
        recipeRepository = mock(SavedRecipeRepository.class);
        mealPlanRepository = mock(MealPlanEntryRepository.class);
        foodLogRepository = mock(FoodLogEntryRepository.class);
        measurementRepository = mock(BodyMeasurementRepository.class);
        biometricsService = mock(BiometricsAnalyticsService.class);
        service = new NutritionAdvancedService(
                recipeRepository, mealPlanRepository, foodLogRepository, measurementRepository, biometricsService);
    }

    @Test
    void recipeCrudAndScaledLoggingWork() {
        SavedRecipe saved = new SavedRecipe();
        saved.setId(1L);
        saved.setName("Porridge Proteico");
        saved.setCategory("BREAKFAST");
        saved.setServingGrams(new BigDecimal("250.0"));
        saved.setCaloriesKcal(new BigDecimal("420.0"));
        saved.setProteinG(new BigDecimal("32.0"));
        saved.setCarbsG(new BigDecimal("50.0"));
        saved.setFatG(new BigDecimal("9.0"));
        saved.setFiberG(new BigDecimal("6.0"));

        doReturn(saved).when(recipeRepository).save(any(SavedRecipe.class));
        SavedRecipe res = service.createRecipe(new SavedRecipeRequest(
                "Porridge Proteico", "BREAKFAST", 1, new BigDecimal("250"),
                new BigDecimal("420"), new BigDecimal("32"), new BigDecimal("50"),
                new BigDecimal("9"), new BigDecimal("6"), "Avena, Whey, Latte", "Cuoci 5 min", true));
        assertEquals("Porridge Proteico", res.getName());

        doReturn(Optional.of(saved)).when(recipeRepository).findById(1L);
        when(foodLogRepository.save(any(FoodLogEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        FoodLogEntry logged = service.logRecipeToDiary(1L,
                new LogRecipeRequest(LocalDate.of(2026, 12, 11), null, new BigDecimal("1.5")));
        assertEquals("RECIPE", logged.getSource());
        assertEquals("BREAKFAST", logged.getMealType());
        assertEquals(new BigDecimal("630.0"), logged.getCaloriesKcal());
        assertEquals(new BigDecimal("48.0"), logged.getProteinG());

        doReturn(Optional.empty()).when(recipeRepository).findById(99L);
        assertThrows(NutritionResourceNotFoundException.class, () -> service.logRecipeToDiary(99L, null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void weeklyMealPlanAggregatesShoppingListAndAppliesDay() {
        MealPlanEntry e1 = new MealPlanEntry();
        e1.setId(1L);
        e1.setDayOfWeek("MONDAY");
        e1.setMealType("LUNCH");
        e1.setTitle("Pollo e Riso");
        e1.setServingGrams(new BigDecimal("300"));
        e1.setCaloriesKcal(new BigDecimal("550"));
        e1.setProteinG(new BigDecimal("48"));
        e1.setCarbsG(new BigDecimal("65"));
        e1.setFatG(new BigDecimal("10"));
        e1.setIngredients("Petto di pollo, Riso basmati");

        MealPlanEntry e2 = new MealPlanEntry();
        e2.setId(2L);
        e2.setDayOfWeek("TUESDAY");
        e2.setMealType("DINNER");
        e2.setTitle("Salmone e Riso");
        e2.setIngredients("Salmone, Riso basmati");

        doReturn(List.of(e1, e2)).when(mealPlanRepository).findAllByOrderByDayOfWeekAscCreatedAtAsc();
        doReturn(List.of()).when(recipeRepository).findAllByOrderByFavoriteDescNameAsc();

        Map<String, Object> plan = service.getWeeklyMealPlan();
        assertEquals(2, plan.get("totalEntries"));
        List<Map<String, Object>> shopping = (List<Map<String, Object>>) plan.get("shoppingList");
        assertEquals(3, shopping.size());
        Map<String, Object> rice = shopping.stream()
                .filter(i -> "Riso basmati".equals(i.get("item")))
                .findFirst().orElseThrow();
        assertEquals(2, rice.get("count"));

        doReturn(List.of(e1)).when(mealPlanRepository).findByDayOfWeekOrderByCreatedAtAsc("MONDAY");
        when(foodLogRepository.save(any(FoodLogEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        List<FoodLogEntry> applied = service.applyPlanDayToDiary("monday", LocalDate.of(2026, 12, 11));
        assertEquals(1, applied.size());
        assertEquals("MEAL_PLAN", applied.get(0).getSource());
        assertEquals("Pollo e Riso", applied.get(0).getFoodName());
    }

    @Test
    void adaptiveTdeeEstimatesExpenditureAndHandlesInsufficientData() {
        LocalDate today = LocalDate.now();
        BodyMeasurement mStart = new BodyMeasurement();
        mStart.setMeasurementDate(today.minusDays(14));
        mStart.setWeightKg(new BigDecimal("80.000"));
        BodyMeasurement mEnd = new BodyMeasurement();
        mEnd.setMeasurementDate(today);
        mEnd.setWeightKg(new BigDecimal("79.500"));

        doReturn(List.of()).when(biometricsService).getRenphoMeasurements();
        doReturn(List.of(mStart, mEnd)).when(measurementRepository).findAllByOrderByMeasurementDateAsc();

        List<FoodLogEntry> foodLogs = List.of(
                calEntry(today.minusDays(10), "2000"),
                calEntry(today.minusDays(5), "2000"),
                calEntry(today.minusDays(1), "2000")
        );
        doReturn(foodLogs).when(foodLogRepository).findByEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(any(), any());

        Map<String, Object> tdee = service.getAdaptiveTdee(28);
        assertEquals(true, tdee.get("hasEnoughData"));
        assertEquals(2275, tdee.get("estimatedTdeeKcal")); // 2000 - (-0.5*7700/14) = 2275
        assertEquals(1875, tdee.get("cutTargetKcal"));
        assertEquals(2525, tdee.get("bulkTargetKcal"));

        doReturn(List.of()).when(measurementRepository).findAllByOrderByMeasurementDateAsc();
        doReturn(List.of()).when(foodLogRepository).findByEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(any(), any());
        Map<String, Object> insufficient = service.getAdaptiveTdee(28);
        assertEquals(false, insufficient.get("hasEnoughData"));
        assertNull(insufficient.get("estimatedTdeeKcal"));
    }

    private static FoodLogEntry calEntry(LocalDate date, String kcal) {
        FoodLogEntry e = new FoodLogEntry();
        e.setEntryDate(date);
        e.setCaloriesKcal(new BigDecimal(kcal));
        return e;
    }
}
