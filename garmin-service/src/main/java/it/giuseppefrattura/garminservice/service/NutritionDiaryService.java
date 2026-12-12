package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.client.OpenFoodFactsClient;
import it.giuseppefrattura.garminservice.dto.FoodLogEntryRequest;
import it.giuseppefrattura.garminservice.dto.FoodSearchResultDto;
import it.giuseppefrattura.garminservice.dto.NutritionGoalRequest;
import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import it.giuseppefrattura.garminservice.model.NutritionGoal;
import it.giuseppefrattura.garminservice.repository.FoodLogEntryRepository;
import it.giuseppefrattura.garminservice.repository.NutritionGoalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Business logic for the daily nutrition diary, macro/calorie goals, and Open Food Facts lookups.
 */
@Service
public class NutritionDiaryService {

    private static final List<String> MEAL_TYPES = List.of("BREAKFAST", "LUNCH", "DINNER", "SNACK");
    private static final Set<String> VALID_MEAL_TYPES = Set.copyOf(MEAL_TYPES);
    private static final Pattern BARCODE_PATTERN = Pattern.compile("^[0-9A-Za-z-]{4,32}$");

    private static final int DEFAULT_CALORIES = 1800;
    private static final BigDecimal DEFAULT_PROTEIN = new BigDecimal("140.0");
    private static final BigDecimal DEFAULT_CARBS = new BigDecimal("180.0");
    private static final BigDecimal DEFAULT_FAT = new BigDecimal("55.0");
    private static final BigDecimal DEFAULT_FIBER = new BigDecimal("25.0");
    private static final int DEFAULT_WATER_ML = 2500;

    private static final BigDecimal MAX_GRAMS = new BigDecimal("10000");
    private static final BigDecimal MAX_CALORIES = new BigDecimal("20000");
    private static final BigDecimal MAX_MACRO = new BigDecimal("5000");
    private static final BigDecimal MAX_SODIUM_MG = new BigDecimal("100000");

    private final FoodLogEntryRepository entryRepository;
    private final NutritionGoalRepository goalRepository;
    private final OpenFoodFactsClient openFoodFactsClient;

    public NutritionDiaryService(
            FoodLogEntryRepository entryRepository,
            NutritionGoalRepository goalRepository,
            OpenFoodFactsClient openFoodFactsClient) {
        this.entryRepository = entryRepository;
        this.goalRepository = goalRepository;
        this.openFoodFactsClient = openFoodFactsClient;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDailySummary(LocalDate requestedDate) {
        LocalDate targetDate = requestedDate != null ? requestedDate : LocalDate.now();
        List<FoodLogEntry> entries = entryRepository.findByEntryDateOrderByCreatedAtAsc(targetDate);
        Map<String, Object> goalMap = resolveGoalForDate(targetDate);

        BigDecimal totalKcal = BigDecimal.ZERO;
        BigDecimal totalProtein = BigDecimal.ZERO;
        BigDecimal totalCarbs = BigDecimal.ZERO;
        BigDecimal totalFat = BigDecimal.ZERO;
        BigDecimal totalFiber = BigDecimal.ZERO;
        BigDecimal totalSugar = BigDecimal.ZERO;
        BigDecimal totalSodium = BigDecimal.ZERO;

        Map<String, BigDecimal[]> mealAccum = new LinkedHashMap<>();
        Map<String, Integer> mealCounts = new LinkedHashMap<>();
        for (String meal : MEAL_TYPES) {
            mealAccum.put(meal, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            mealCounts.put(meal, 0);
        }

        for (FoodLogEntry e : entries) {
            BigDecimal kcal = zeroIfNull(e.getCaloriesKcal());
            BigDecimal pro = zeroIfNull(e.getProteinG());
            BigDecimal carb = zeroIfNull(e.getCarbsG());
            BigDecimal fat = zeroIfNull(e.getFatG());

            totalKcal = totalKcal.add(kcal);
            totalProtein = totalProtein.add(pro);
            totalCarbs = totalCarbs.add(carb);
            totalFat = totalFat.add(fat);
            totalFiber = totalFiber.add(zeroIfNull(e.getFiberG()));
            totalSugar = totalSugar.add(zeroIfNull(e.getSugarG()));
            totalSodium = totalSodium.add(zeroIfNull(e.getSodiumMg()));

            String key = VALID_MEAL_TYPES.contains(e.getMealType()) ? e.getMealType() : "SNACK";
            BigDecimal[] acc = mealAccum.get(key);
            acc[0] = acc[0].add(kcal);
            acc[1] = acc[1].add(pro);
            acc[2] = acc[2].add(carb);
            acc[3] = acc[3].add(fat);
            mealCounts.compute(key, (k, v) -> (v == null ? 0 : v) + 1);
        }

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("caloriesKcal", scale1(totalKcal));
        totals.put("proteinG", scale1(totalProtein));
        totals.put("carbsG", scale1(totalCarbs));
        totals.put("fatG", scale1(totalFat));
        totals.put("fiberG", scale1(totalFiber));
        totals.put("sugarG", scale1(totalSugar));
        totals.put("sodiumMg", scale1(totalSodium));

        BigDecimal goalKcal = BigDecimal.valueOf((Integer) goalMap.get("caloriesKcal"));
        BigDecimal goalPro = (BigDecimal) goalMap.get("proteinG");
        BigDecimal goalCarb = (BigDecimal) goalMap.get("carbsG");
        BigDecimal goalFat = (BigDecimal) goalMap.get("fatG");

        Map<String, Object> remaining = new LinkedHashMap<>();
        remaining.put("caloriesKcal", scale1(goalKcal.subtract(totalKcal)));
        remaining.put("proteinG", scale1(goalPro.subtract(totalProtein)));
        remaining.put("carbsG", scale1(goalCarb.subtract(totalCarbs)));
        remaining.put("fatG", scale1(goalFat.subtract(totalFat)));

        Map<String, Map<String, Object>> byMealType = new LinkedHashMap<>();
        for (String meal : MEAL_TYPES) {
            BigDecimal[] acc = mealAccum.get(meal);
            Map<String, Object> sub = new LinkedHashMap<>();
            sub.put("count", mealCounts.get(meal));
            sub.put("caloriesKcal", scale1(acc[0]));
            sub.put("proteinG", scale1(acc[1]));
            sub.put("carbsG", scale1(acc[2]));
            sub.put("fatG", scale1(acc[3]));
            byMealType.put(meal, sub);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("date", targetDate);
        summary.put("goal", goalMap);
        summary.put("entries", entries);
        summary.put("totals", totals);
        summary.put("remaining", remaining);
        summary.put("byMealType", byMealType);
        return summary;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getDailyTrend(int days) {
        int clampedDays = Math.max(1, Math.min(days, 90));
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(clampedDays - 1L);

        List<FoodLogEntry> entries = entryRepository
                .findByEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(startDate, endDate);

        Map<LocalDate, BigDecimal[]> byDate = new LinkedHashMap<>();
        for (int i = 0; i < clampedDays; i++) {
            LocalDate d = startDate.plusDays(i);
            byDate.put(d, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
        }

        for (FoodLogEntry e : entries) {
            BigDecimal[] acc = byDate.get(e.getEntryDate());
            if (acc == null) {
                continue;
            }
            acc[0] = acc[0].add(zeroIfNull(e.getCaloriesKcal()));
            acc[1] = acc[1].add(zeroIfNull(e.getProteinG()));
            acc[2] = acc[2].add(zeroIfNull(e.getCarbsG()));
            acc[3] = acc[3].add(zeroIfNull(e.getFatG()));
        }

        int goalCalories = (Integer) resolveGoalForDate(endDate).get("caloriesKcal");
        return byDate.entrySet().stream().map(entry -> {
            BigDecimal[] acc = entry.getValue();
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", entry.getKey());
            point.put("caloriesKcal", scale1(acc[0]));
            point.put("proteinG", scale1(acc[1]));
            point.put("carbsG", scale1(acc[2]));
            point.put("fatG", scale1(acc[3]));
            point.put("goalCalories", goalCalories);
            return point;
        }).toList();
    }

    @Transactional
    public FoodLogEntry addEntry(FoodLogEntryRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Food entry payload is required.");
        }
        FoodLogEntry entry = new FoodLogEntry();
        validateAndApplyEntry(entry, req);
        return entryRepository.save(entry);
    }

    @Transactional
    public FoodLogEntry updateEntry(Long id, FoodLogEntryRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Food entry payload is required.");
        }
        FoodLogEntry existing = entryRepository.findById(id)
                .orElseThrow(() -> new NutritionEntryNotFoundException("Food entry not found: " + id));
        validateAndApplyEntry(existing, req);
        return entryRepository.save(existing);
    }

    @Transactional
    public void deleteEntry(Long id) {
        if (!entryRepository.existsById(id)) {
            throw new NutritionEntryNotFoundException("Food entry not found: " + id);
        }
        entryRepository.deleteById(id);
    }

    @Transactional
    public NutritionGoal saveGoal(NutritionGoalRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Nutrition goal payload is required.");
        }
        if (req.caloriesKcal() == null || req.caloriesKcal() < 500 || req.caloriesKcal() > 10000) {
            throw new IllegalArgumentException("Calories goal must be between 500 and 10000 kcal.");
        }
        BigDecimal protein = requireNonNegative(req.proteinG(), "Proteine", MAX_MACRO);
        BigDecimal carbs = requireNonNegative(req.carbsG(), "Carboidrati", MAX_MACRO);
        BigDecimal fat = requireNonNegative(req.fatG(), "Grassi", MAX_MACRO);
        BigDecimal fiber = req.fiberG() != null ? requireNonNegative(req.fiberG(), "Fibre", MAX_MACRO) : DEFAULT_FIBER;
        Integer water = req.waterMl() != null ? req.waterMl() : DEFAULT_WATER_ML;
        if (water < 0 || water > 15000) {
            throw new IllegalArgumentException("Water goal must be between 0 and 15000 ml.");
        }

        LocalDate effectiveDate = req.effectiveDate() != null ? req.effectiveDate() : LocalDate.now();
        NutritionGoal goal = goalRepository.findByEffectiveDate(effectiveDate).orElseGet(NutritionGoal::new);
        goal.setEffectiveDate(effectiveDate);
        goal.setCaloriesKcal(req.caloriesKcal());
        goal.setProteinG(protein);
        goal.setCarbsG(carbs);
        goal.setFatG(fat);
        goal.setFiberG(fiber);
        goal.setWaterMl(water);
        return goalRepository.save(goal);
    }

    public List<FoodSearchResultDto> searchFoods(String query) {
        if (query == null || query.trim().length() < 2) {
            throw new IllegalArgumentException("Search query must contain at least 2 characters.");
        }
        return openFoodFactsClient.searchByName(query.trim(), 12);
    }

    public Optional<FoodSearchResultDto> lookupBarcode(String barcode) {
        if (barcode == null) {
            throw new IllegalArgumentException("Barcode is required.");
        }
        String cleaned = barcode.trim();
        if (!BARCODE_PATTERN.matcher(cleaned).matches()) {
            throw new IllegalArgumentException("Invalid barcode format.");
        }
        return openFoodFactsClient.lookupByBarcode(cleaned);
    }

    private Map<String, Object> resolveGoalForDate(LocalDate date) {
        Optional<NutritionGoal> found = goalRepository
                .findTopByEffectiveDateLessThanEqualOrderByEffectiveDateDesc(date)
                .or(goalRepository::findTopByOrderByEffectiveDateDesc);

        Map<String, Object> map = new LinkedHashMap<>();
        if (found.isPresent()) {
            NutritionGoal g = found.get();
            map.put("id", g.getId());
            map.put("effectiveDate", g.getEffectiveDate());
            map.put("caloriesKcal", g.getCaloriesKcal());
            map.put("proteinG", g.getProteinG());
            map.put("carbsG", g.getCarbsG());
            map.put("fatG", g.getFatG());
            map.put("fiberG", g.getFiberG() != null ? g.getFiberG() : DEFAULT_FIBER);
            map.put("waterMl", g.getWaterMl() != null ? g.getWaterMl() : DEFAULT_WATER_ML);
            map.put("isDefault", false);
        } else {
            map.put("effectiveDate", date);
            map.put("caloriesKcal", DEFAULT_CALORIES);
            map.put("proteinG", DEFAULT_PROTEIN);
            map.put("carbsG", DEFAULT_CARBS);
            map.put("fatG", DEFAULT_FAT);
            map.put("fiberG", DEFAULT_FIBER);
            map.put("waterMl", DEFAULT_WATER_ML);
            map.put("isDefault", true);
        }
        return map;
    }

    private static void validateAndApplyEntry(FoodLogEntry target, FoodLogEntryRequest req) {
        if (req.entryDate() == null) {
            throw new IllegalArgumentException("Entry date is required.");
        }
        if (req.mealType() == null || req.mealType().isBlank()) {
            throw new IllegalArgumentException("Meal type is required.");
        }
        String mealType = req.mealType().trim().toUpperCase(Locale.ROOT);
        if (!VALID_MEAL_TYPES.contains(mealType)) {
            throw new IllegalArgumentException("Meal type must be one of BREAKFAST, LUNCH, DINNER, SNACK.");
        }
        String foodName = normalizeRequired(req.foodName(), "Nome alimento", 255);

        BigDecimal servingGrams = req.servingGrams();
        if (servingGrams == null || servingGrams.compareTo(BigDecimal.ZERO) <= 0 || servingGrams.compareTo(MAX_GRAMS) > 0) {
            throw new IllegalArgumentException("Serving grams must be greater than 0 and at most 10000.");
        }

        BigDecimal calories = requireNonNegative(req.caloriesKcal(), "Calorie", MAX_CALORIES);
        BigDecimal protein = optionalNonNegative(req.proteinG(), "Proteine", MAX_MACRO);
        BigDecimal carbs = optionalNonNegative(req.carbsG(), "Carboidrati", MAX_MACRO);
        BigDecimal fat = optionalNonNegative(req.fatG(), "Grassi", MAX_MACRO);
        BigDecimal fiber = optionalNonNegative(req.fiberG(), "Fibre", MAX_MACRO);
        BigDecimal sugar = optionalNonNegative(req.sugarG(), "Zuccheri", MAX_MACRO);
        BigDecimal sodium = optionalNonNegative(req.sodiumMg(), "Sodio", MAX_SODIUM_MG);

        String source = normalizeOptional(req.source(), "Sorgente", 30);
        target.setEntryDate(req.entryDate());
        target.setMealType(mealType);
        target.setFoodName(foodName);
        target.setBrand(normalizeOptional(req.brand(), "Marca", 150));
        target.setBarcode(normalizeOptional(req.barcode(), "Barcode", 64));
        target.setSource(source != null ? source.toUpperCase(Locale.ROOT) : "MANUAL");
        target.setServingGrams(servingGrams);
        target.setCaloriesKcal(calories);
        target.setProteinG(protein);
        target.setCarbsG(carbs);
        target.setFatG(fat);
        target.setFiberG(fiber);
        target.setSugarG(sugar);
        target.setSodiumMg(sodium);
        target.setAllergens(normalizeOptional(req.allergens(), "Allergeni", 255));
        target.setNotes(normalizeOptional(req.notes(), "Note", 500));
    }

    private static BigDecimal requireNonNegative(BigDecimal value, String field, BigDecimal max) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required.");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(max) > 0) {
            throw new IllegalArgumentException(field + " must be between 0 and " + max + ".");
        }
        return value;
    }

    private static BigDecimal optionalNonNegative(BigDecimal value, String field, BigDecimal max) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(max) > 0) {
            throw new IllegalArgumentException(field + " must be between 0 and " + max + ".");
        }
        return value;
    }

    private static String normalizeRequired(String raw, String field, int maxLength) {
        String trimmed = normalizeOptional(raw, field, maxLength);
        if (trimmed == null) {
            throw new IllegalArgumentException(field + " is required.");
        }
        return trimmed;
    }

    private static String normalizeOptional(String raw, String field, int maxLength) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(field + " cannot exceed " + maxLength + " characters.");
        }
        return trimmed;
    }

    private static BigDecimal zeroIfNull(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static BigDecimal scale1(BigDecimal v) {
        return v.setScale(1, RoundingMode.HALF_UP);
    }

    public static class NutritionEntryNotFoundException extends RuntimeException {
        public NutritionEntryNotFoundException(String message) {
            super(message);
        }
    }
}
