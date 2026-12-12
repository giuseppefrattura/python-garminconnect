package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.client.OpenFoodFactsClient;
import it.giuseppefrattura.garminservice.dto.FoodLogEntryRequest;
import it.giuseppefrattura.garminservice.dto.FoodSearchResultDto;
import it.giuseppefrattura.garminservice.dto.NutritionGoalRequest;
import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import it.giuseppefrattura.garminservice.model.NutritionGoal;
import it.giuseppefrattura.garminservice.repository.FoodLogEntryRepository;
import it.giuseppefrattura.garminservice.repository.NutritionGoalRepository;
import it.giuseppefrattura.garminservice.service.NutritionDiaryService.NutritionEntryNotFoundException;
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

class NutritionDiaryServiceTest {

    private FoodLogEntryRepository entryRepository;
    private NutritionGoalRepository goalRepository;
    private OpenFoodFactsClient offClient;
    private NutritionDiaryService service;

    @BeforeEach
    void setUp() {
        entryRepository = mock(FoodLogEntryRepository.class);
        goalRepository = mock(NutritionGoalRepository.class);
        offClient = mock(OpenFoodFactsClient.class);
        service = new NutritionDiaryService(entryRepository, goalRepository, offClient);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getDailySummaryAggregatesTotalsRemainingAndMealsWithDefaultGoal() {
        LocalDate date = LocalDate.of(2026, 12, 11);
        FoodLogEntry e1 = makeEntry(1L, date, "BREAKFAST", "400", "30", "45", "10");
        FoodLogEntry e2 = makeEntry(2L, date, "LUNCH", "650", "50", "70", "18");

        when(entryRepository.findByEntryDateOrderByCreatedAtAsc(date)).thenReturn(List.of(e1, e2));
        when(goalRepository.findTopByEffectiveDateLessThanEqualOrderByEffectiveDateDesc(date)).thenReturn(Optional.empty());
        when(goalRepository.findTopByOrderByEffectiveDateDesc()).thenReturn(Optional.empty());

        Map<String, Object> summary = service.getDailySummary(date);

        Map<String, Object> goal = (Map<String, Object>) summary.get("goal");
        assertEquals(true, goal.get("isDefault"));
        assertEquals(1800, goal.get("caloriesKcal"));

        Map<String, Object> totals = (Map<String, Object>) summary.get("totals");
        assertEquals(new BigDecimal("1050.0"), totals.get("caloriesKcal"));
        assertEquals(new BigDecimal("80.0"), totals.get("proteinG"));

        Map<String, Object> remaining = (Map<String, Object>) summary.get("remaining");
        assertEquals(new BigDecimal("750.0"), remaining.get("caloriesKcal"));

        Map<String, Map<String, Object>> byMeal = (Map<String, Map<String, Object>>) summary.get("byMealType");
        assertEquals(1, byMeal.get("BREAKFAST").get("count"));
        assertEquals(new BigDecimal("650.0"), byMeal.get("LUNCH").get("caloriesKcal"));
        assertEquals(0, byMeal.get("DINNER").get("count"));
    }

    @Test
    void addUpdateDeleteAndValidationWorkCorrectly() {
        LocalDate date = LocalDate.of(2026, 12, 11);
        when(entryRepository.save(any(FoodLogEntry.class))).thenAnswer(inv -> {
            FoodLogEntry saved = inv.getArgument(0);
            if (saved.getId() == null) saved.setId(10L);
            return saved;
        });

        FoodLogEntryRequest req = new FoodLogEntryRequest(
                date, "lunch", "Petto di pollo", "Fattoria", null, "manual",
                new BigDecimal("200"), new BigDecimal("220"), new BigDecimal("46"),
                BigDecimal.ZERO, new BigDecimal("2.4"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("130"), null, "  Piastra  ");

        FoodLogEntry created = service.addEntry(req);
        assertEquals(10L, created.getId());
        assertEquals("LUNCH", created.getMealType());
        assertEquals("MANUAL", created.getSource());
        assertEquals("Piastra", created.getNotes());

        when(entryRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(NutritionEntryNotFoundException.class, () -> service.updateEntry(99L, req));

        when(entryRepository.existsById(10L)).thenReturn(true);
        service.deleteEntry(10L);
        verify(entryRepository).deleteById(10L);

        when(entryRepository.existsById(404L)).thenReturn(false);
        assertThrows(NutritionEntryNotFoundException.class, () -> service.deleteEntry(404L));

        FoodLogEntryRequest badMeal = new FoodLogEntryRequest(
                date, "BRUNCH", "Pane", null, null, null,
                new BigDecimal("50"), new BigDecimal("120"), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                null, null, null, null, null);
        assertThrows(IllegalArgumentException.class, () -> service.addEntry(badMeal));
    }

    @Test
    void saveGoalUpsertsAndSearchValidates() {
        LocalDate date = LocalDate.of(2026, 12, 11);
        when(goalRepository.findByEffectiveDate(date)).thenReturn(Optional.empty());
        when(goalRepository.save(any(NutritionGoal.class))).thenAnswer(inv -> inv.getArgument(0));

        NutritionGoal goal = service.saveGoal(new NutritionGoalRequest(
                date, 2100, new BigDecimal("160"), new BigDecimal("220"), new BigDecimal("60"), null, 3000));
        assertEquals(2100, goal.getCaloriesKcal());
        assertEquals(new BigDecimal("25.0"), goal.getFiberG());

        assertThrows(IllegalArgumentException.class, () -> service.saveGoal(
                new NutritionGoalRequest(date, 200, new BigDecimal("100"), BigDecimal.ZERO, BigDecimal.ZERO, null, null)));

        assertThrows(IllegalArgumentException.class, () -> service.searchFoods("a"));
        when(offClient.searchByName("riso", 12)).thenReturn(List.of(mock(FoodSearchResultDto.class)));
        assertEquals(1, service.searchFoods(" riso ").size());

        assertThrows(IllegalArgumentException.class, () -> service.lookupBarcode("bad code!"));
    }

    private static FoodLogEntry makeEntry(Long id, LocalDate date, String meal, String kcal, String p, String c, String f) {
        FoodLogEntry e = new FoodLogEntry();
        e.setId(id);
        e.setEntryDate(date);
        e.setMealType(meal);
        e.setFoodName("Item " + id);
        e.setServingGrams(new BigDecimal("100.0"));
        e.setCaloriesKcal(new BigDecimal(kcal));
        e.setProteinG(new BigDecimal(p));
        e.setCarbsG(new BigDecimal(c));
        e.setFatG(new BigDecimal(f));
        return e;
    }
}
