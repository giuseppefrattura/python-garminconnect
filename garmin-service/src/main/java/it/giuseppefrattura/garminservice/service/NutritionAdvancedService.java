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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Service for saved recipes, editable weekly meal plan with automatic shopping list,
 * and adaptive TDEE calculation combining food diary calories with weight trends.
 */
@Service
public class NutritionAdvancedService {

    private static final List<String> DAYS_OF_WEEK = List.of(
            "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"
    );
    private static final Set<String> VALID_DAYS = Set.copyOf(DAYS_OF_WEEK);
    private static final List<String> MEAL_TYPES = List.of("BREAKFAST", "LUNCH", "DINNER", "SNACK");
    private static final Set<String> VALID_MEAL_TYPES = Set.copyOf(MEAL_TYPES);
    private static final Set<String> VALID_CATEGORIES = Set.of("BREAKFAST", "LUNCH", "DINNER", "SNACK", "ANY");

    private static final BigDecimal MAX_GRAMS = new BigDecimal("10000");
    private static final BigDecimal MAX_CALORIES = new BigDecimal("20000");
    private static final BigDecimal MAX_MACRO = new BigDecimal("5000");
    private static final double MIN_QUALIFYING_CALORIES = 500.0;
    private static final double KCAL_PER_KG = 7700.0;

    private final SavedRecipeRepository recipeRepository;
    private final MealPlanEntryRepository mealPlanRepository;
    private final FoodLogEntryRepository foodLogRepository;
    private final BodyMeasurementRepository measurementRepository;
    private final BiometricsAnalyticsService biometricsService;

    public NutritionAdvancedService(
            SavedRecipeRepository recipeRepository,
            MealPlanEntryRepository mealPlanRepository,
            FoodLogEntryRepository foodLogRepository,
            BodyMeasurementRepository measurementRepository,
            BiometricsAnalyticsService biometricsService) {
        this.recipeRepository = recipeRepository;
        this.mealPlanRepository = mealPlanRepository;
        this.foodLogRepository = foodLogRepository;
        this.measurementRepository = measurementRepository;
        this.biometricsService = biometricsService;
    }

    // -------------------------------------------------------------------------
    // Saved Recipes
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<SavedRecipe> getAllRecipes() {
        return recipeRepository.findAllByOrderByFavoriteDescNameAsc();
    }

    @Transactional
    public SavedRecipe createRecipe(SavedRecipeRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Recipe payload is required.");
        }
        SavedRecipe recipe = new SavedRecipe();
        validateAndApplyRecipe(recipe, req);
        return recipeRepository.save(recipe);
    }

    @Transactional
    public SavedRecipe updateRecipe(Long id, SavedRecipeRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Recipe payload is required.");
        }
        SavedRecipe existing = recipeRepository.findById(id)
                .orElseThrow(() -> new NutritionResourceNotFoundException("Recipe not found: " + id));
        validateAndApplyRecipe(existing, req);
        return recipeRepository.save(existing);
    }

    @Transactional
    public void deleteRecipe(Long id) {
        if (!recipeRepository.existsById(id)) {
            throw new NutritionResourceNotFoundException("Recipe not found: " + id);
        }
        recipeRepository.deleteById(id);
    }

    @Transactional
    public FoodLogEntry logRecipeToDiary(Long recipeId, LogRecipeRequest req) {
        SavedRecipe recipe = recipeRepository.findById(recipeId)
                .orElseThrow(() -> new NutritionResourceNotFoundException("Recipe not found: " + recipeId));

        LocalDate entryDate = (req != null && req.entryDate() != null) ? req.entryDate() : LocalDate.now();
        String defaultMeal = VALID_MEAL_TYPES.contains(recipe.getCategory()) ? recipe.getCategory() : "LUNCH";
        String mealType = (req != null && req.mealType() != null && !req.mealType().isBlank())
                ? req.mealType().trim().toUpperCase(Locale.ROOT)
                : defaultMeal;
        if (!VALID_MEAL_TYPES.contains(mealType)) {
            throw new IllegalArgumentException("Meal type must be one of BREAKFAST, LUNCH, DINNER, SNACK.");
        }

        BigDecimal servingsCount = (req != null && req.servingsCount() != null) ? req.servingsCount() : BigDecimal.ONE;
        if (servingsCount.compareTo(BigDecimal.ZERO) <= 0 || servingsCount.compareTo(new BigDecimal("20")) > 0) {
            throw new IllegalArgumentException("Servings count must be greater than 0 and at most 20.");
        }

        FoodLogEntry entry = new FoodLogEntry();
        entry.setEntryDate(entryDate);
        entry.setMealType(mealType);
        entry.setFoodName(recipe.getName());
        entry.setSource("RECIPE");
        entry.setServingGrams(scaleValue(zeroIfNull(recipe.getServingGrams()), servingsCount));
        entry.setCaloriesKcal(scaleValue(zeroIfNull(recipe.getCaloriesKcal()), servingsCount));
        entry.setProteinG(scaleValue(zeroIfNull(recipe.getProteinG()), servingsCount));
        entry.setCarbsG(scaleValue(zeroIfNull(recipe.getCarbsG()), servingsCount));
        entry.setFatG(scaleValue(zeroIfNull(recipe.getFatG()), servingsCount));
        entry.setFiberG(scaleValue(zeroIfNull(recipe.getFiberG()), servingsCount));
        entry.setSugarG(BigDecimal.ZERO);
        entry.setSodiumMg(BigDecimal.ZERO);
        entry.setNotes("Da ricetta salvata (" + servingsCount.stripTrailingZeros().toPlainString() + " porz.)");
        return foodLogRepository.save(entry);
    }

    // -------------------------------------------------------------------------
    // Dynamic Weekly Meal Plan & Automatic Shopping List
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> getWeeklyMealPlan() {
        List<MealPlanEntry> allEntries = mealPlanRepository.findAllByOrderByDayOfWeekAscCreatedAtAsc();
        Map<Long, SavedRecipe> recipesById = recipeRepository.findAllByOrderByFavoriteDescNameAsc().stream()
                .collect(Collectors.toMap(SavedRecipe::getId, r -> r));

        Map<String, List<MealPlanEntry>> grouped = new LinkedHashMap<>();
        for (String day : DAYS_OF_WEEK) {
            grouped.put(day, new ArrayList<>());
        }
        for (MealPlanEntry e : allEntries) {
            String key = VALID_DAYS.contains(e.getDayOfWeek()) ? e.getDayOfWeek() : "MONDAY";
            grouped.get(key).add(e);
        }

        Map<String, Object> daysMap = new LinkedHashMap<>();
        Map<String, Integer> shoppingCounts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        for (String day : DAYS_OF_WEEK) {
            List<MealPlanEntry> dayEntries = grouped.get(day);
            dayEntries.sort(Comparator.comparingInt(e -> mealOrder(e.getMealType())));

            BigDecimal kcal = BigDecimal.ZERO;
            BigDecimal pro = BigDecimal.ZERO;
            BigDecimal carb = BigDecimal.ZERO;
            BigDecimal fat = BigDecimal.ZERO;

            for (MealPlanEntry e : dayEntries) {
                kcal = kcal.add(zeroIfNull(e.getCaloriesKcal()));
                pro = pro.add(zeroIfNull(e.getProteinG()));
                carb = carb.add(zeroIfNull(e.getCarbsG()));
                fat = fat.add(zeroIfNull(e.getFatG()));

                String rawIngredients = e.getIngredients();
                if ((rawIngredients == null || rawIngredients.isBlank()) && e.getRecipeId() != null) {
                    SavedRecipe linked = recipesById.get(e.getRecipeId());
                    if (linked != null) {
                        rawIngredients = linked.getIngredients();
                    }
                }
                collectIngredients(rawIngredients, shoppingCounts);
            }

            Map<String, Object> totals = new LinkedHashMap<>();
            totals.put("caloriesKcal", kcal.setScale(1, RoundingMode.HALF_UP));
            totals.put("proteinG", pro.setScale(1, RoundingMode.HALF_UP));
            totals.put("carbsG", carb.setScale(1, RoundingMode.HALF_UP));
            totals.put("fatG", fat.setScale(1, RoundingMode.HALF_UP));

            Map<String, Object> dayObj = new LinkedHashMap<>();
            dayObj.put("entries", dayEntries);
            dayObj.put("totals", totals);
            daysMap.put(day, dayObj);
        }

        List<Map<String, Object>> shoppingList = shoppingCounts.entrySet().stream().map(e -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("item", e.getKey());
            item.put("count", e.getValue());
            return item;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("days", daysMap);
        result.put("shoppingList", shoppingList);
        result.put("totalEntries", allEntries.size());
        return result;
    }

    @Transactional
    public MealPlanEntry addMealPlanEntry(MealPlanEntryRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Meal plan entry payload is required.");
        }
        MealPlanEntry entry = new MealPlanEntry();
        validateAndApplyPlanEntry(entry, req);
        return mealPlanRepository.save(entry);
    }

    @Transactional
    public MealPlanEntry updateMealPlanEntry(Long id, MealPlanEntryRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Meal plan entry payload is required.");
        }
        MealPlanEntry existing = mealPlanRepository.findById(id)
                .orElseThrow(() -> new NutritionResourceNotFoundException("Meal plan entry not found: " + id));
        validateAndApplyPlanEntry(existing, req);
        return mealPlanRepository.save(existing);
    }

    @Transactional
    public void deleteMealPlanEntry(Long id) {
        if (!mealPlanRepository.existsById(id)) {
            throw new NutritionResourceNotFoundException("Meal plan entry not found: " + id);
        }
        mealPlanRepository.deleteById(id);
    }

    @Transactional
    public List<FoodLogEntry> applyPlanDayToDiary(String dayOfWeek, LocalDate targetDate) {
        String normalizedDay = normalizeDay(dayOfWeek);
        LocalDate date = targetDate != null ? targetDate : LocalDate.now();
        List<MealPlanEntry> planned = mealPlanRepository.findByDayOfWeekOrderByCreatedAtAsc(normalizedDay);
        if (planned.isEmpty()) {
            throw new IllegalArgumentException("Nessun pasto pianificato per " + normalizedDay + ".");
        }

        List<FoodLogEntry> created = new ArrayList<>();
        for (MealPlanEntry p : planned) {
            FoodLogEntry entry = new FoodLogEntry();
            entry.setEntryDate(date);
            entry.setMealType(VALID_MEAL_TYPES.contains(p.getMealType()) ? p.getMealType() : "LUNCH");
            entry.setFoodName(p.getTitle());
            entry.setSource("MEAL_PLAN");
            entry.setServingGrams(p.getServingGrams() != null && p.getServingGrams().compareTo(BigDecimal.ZERO) > 0
                    ? p.getServingGrams() : new BigDecimal("100.0"));
            entry.setCaloriesKcal(zeroIfNull(p.getCaloriesKcal()));
            entry.setProteinG(zeroIfNull(p.getProteinG()));
            entry.setCarbsG(zeroIfNull(p.getCarbsG()));
            entry.setFatG(zeroIfNull(p.getFatG()));
            entry.setFiberG(BigDecimal.ZERO);
            entry.setSugarG(BigDecimal.ZERO);
            entry.setSodiumMg(BigDecimal.ZERO);
            entry.setNotes(p.getNotes() != null ? p.getNotes() : "Da piano settimanale (" + normalizedDay + ")");
            created.add(foodLogRepository.save(entry));
        }
        return created;
    }

    // -------------------------------------------------------------------------
    // Adaptive TDEE Calculation
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> getAdaptiveTdee(int days) {
        int windowDays = Math.max(7, Math.min(days, 90));
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(windowDays - 1L);

        // 1. Collect weight snapshots from BodyMeasurement + Renpho
        TreeMap<LocalDate, Double> weightsByDate = new TreeMap<>();
        for (Map<String, Object> row : biometricsService.getRenphoMeasurements()) {
            LocalDate date = extractRenphoDate(row);
            Double weight = extractRenphoWeight(row);
            if (date != null && weight != null && weight > 20 && weight < 400
                    && !date.isBefore(startDate) && !date.isAfter(endDate)) {
                weightsByDate.put(date, weight);
            }
        }
        for (BodyMeasurement bm : measurementRepository.findAllByOrderByMeasurementDateAsc()) {
            LocalDate date = bm.getMeasurementDate();
            if (date != null && bm.getWeightKg() != null
                    && !date.isBefore(startDate) && !date.isAfter(endDate)) {
                weightsByDate.put(date, bm.getWeightKg().doubleValue());
            }
        }

        // 2. Collect daily food log calories
        TreeMap<LocalDate, Double> caloriesByDate = new TreeMap<>();
        List<FoodLogEntry> foodLogs = foodLogRepository
                .findByEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(startDate, endDate);
        for (FoodLogEntry e : foodLogs) {
            if (e.getEntryDate() != null && e.getCaloriesKcal() != null) {
                caloriesByDate.merge(e.getEntryDate(), e.getCaloriesKcal().doubleValue(), Double::sum);
            }
        }

        List<Double> qualifyingCals = caloriesByDate.values().stream()
                .filter(c -> c >= MIN_QUALIFYING_CALORIES)
                .toList();
        Double avgDailyCalories = qualifyingCals.isEmpty()
                ? null
                : round1(qualifyingCals.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));

        Double startWeightKg = null;
        Double endWeightKg = null;
        Double weightChangeKg = null;
        long spanDays = 0;

        if (!weightsByDate.isEmpty()) {
            List<Map.Entry<LocalDate, Double>> wList = new ArrayList<>(weightsByDate.entrySet());
            int n = wList.size();
            int edge = n >= 4 ? 3 : 1;
            startWeightKg = round2(wList.subList(0, edge).stream().mapToDouble(Map.Entry::getValue).average().orElse(0));
            endWeightKg = round2(wList.subList(n - edge, n).stream().mapToDouble(Map.Entry::getValue).average().orElse(0));
            weightChangeKg = round2(endWeightKg - startWeightKg);
            spanDays = ChronoUnit.DAYS.between(wList.get(0).getKey(), wList.get(n - 1).getKey());
        }

        boolean hasEnoughData = qualifyingCals.size() >= 3 && weightsByDate.size() >= 2 && spanDays >= 3;
        Integer estimatedTdeeKcal = null;
        Integer cutTargetKcal = null;
        Integer maintainTargetKcal = null;
        Integer bulkTargetKcal = null;
        Double dailyEnergyDelta = null;
        String message;

        if (hasEnoughData && avgDailyCalories != null && weightChangeKg != null) {
            dailyEnergyDelta = round1((weightChangeKg * KCAL_PER_KG) / spanDays);
            int rawTdee = (int) Math.round(avgDailyCalories - dailyEnergyDelta);
            estimatedTdeeKcal = Math.max(1000, Math.min(rawTdee, 6000));
            cutTargetKcal = Math.max(1200, estimatedTdeeKcal - 400);
            maintainTargetKcal = estimatedTdeeKcal;
            bulkTargetKcal = estimatedTdeeKcal + 250;
            message = "Stima calcolata su " + qualifyingCals.size() + " giorni di diario alimentare e "
                    + weightsByDate.size() + " pesate (" + spanDays + " giorni).";
        } else {
            message = "Servono almeno 3 giorni con diario >= 500 kcal e 2 pesate distanti almeno 3 giorni "
                    + "(attuali: " + qualifyingCals.size() + " giorni cibo, " + weightsByDate.size() + " pesate).";
        }

        Set<LocalDate> allSeriesDates = new TreeSet<>();
        allSeriesDates.addAll(weightsByDate.keySet());
        allSeriesDates.addAll(caloriesByDate.keySet());
        List<Map<String, Object>> series = allSeriesDates.stream().map(d -> {
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("date", d);
            pt.put("weightKg", weightsByDate.get(d) != null ? round2(weightsByDate.get(d)) : null);
            pt.put("caloriesKcal", caloriesByDate.get(d) != null ? round1(caloriesByDate.get(d)) : null);
            return pt;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("windowDays", windowDays);
        result.put("startDate", startDate);
        result.put("endDate", endDate);
        result.put("hasEnoughData", hasEnoughData);
        result.put("message", message);
        result.put("qualifyingCalorieDays", qualifyingCals.size());
        result.put("weightPoints", weightsByDate.size());
        result.put("spanDays", spanDays);
        result.put("avgDailyCalories", avgDailyCalories);
        result.put("startWeightKg", startWeightKg);
        result.put("endWeightKg", endWeightKg);
        result.put("weightChangeKg", weightChangeKg);
        result.put("dailyEnergyDelta", dailyEnergyDelta);
        result.put("estimatedTdeeKcal", estimatedTdeeKcal);
        result.put("cutTargetKcal", cutTargetKcal);
        result.put("maintainTargetKcal", maintainTargetKcal);
        result.put("bulkTargetKcal", bulkTargetKcal);
        result.put("series", series);
        return result;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static void validateAndApplyRecipe(SavedRecipe target, SavedRecipeRequest req) {
        String name = normalizeRequired(req.name(), "Nome ricetta", 150);
        String catRaw = normalizeOptional(req.category(), "Categoria", 30);
        String category = catRaw != null ? catRaw.toUpperCase(Locale.ROOT) : "LUNCH";
        if (!VALID_CATEGORIES.contains(category)) {
            throw new IllegalArgumentException("Invalid recipe category.");
        }
        int servings = req.servings() != null ? req.servings() : 1;
        if (servings < 1 || servings > 50) {
            throw new IllegalArgumentException("Servings must be between 1 and 50.");
        }
        BigDecimal servingGrams = req.servingGrams() != null ? req.servingGrams() : new BigDecimal("100.0");
        if (servingGrams.compareTo(BigDecimal.ZERO) <= 0 || servingGrams.compareTo(MAX_GRAMS) > 0) {
            throw new IllegalArgumentException("Serving grams must be between 0 and 10000.");
        }

        target.setName(name);
        target.setCategory(category);
        target.setServings(servings);
        target.setServingGrams(servingGrams);
        target.setCaloriesKcal(requireNonNegative(req.caloriesKcal(), "Calorie", MAX_CALORIES));
        target.setProteinG(optionalNonNegative(req.proteinG(), "Proteine", MAX_MACRO));
        target.setCarbsG(optionalNonNegative(req.carbsG(), "Carboidrati", MAX_MACRO));
        target.setFatG(optionalNonNegative(req.fatG(), "Grassi", MAX_MACRO));
        target.setFiberG(optionalNonNegative(req.fiberG(), "Fibre", MAX_MACRO));
        target.setIngredients(normalizeOptional(req.ingredients(), "Ingredienti", 1500));
        target.setInstructions(normalizeOptional(req.instructions(), "Procedimento", 1500));
        target.setFavorite(req.favorite() != null ? req.favorite() : Boolean.FALSE);
    }

    private static void validateAndApplyPlanEntry(MealPlanEntry target, MealPlanEntryRequest req) {
        String day = normalizeDay(req.dayOfWeek());
        if (req.mealType() == null || req.mealType().isBlank()) {
            throw new IllegalArgumentException("Meal type is required.");
        }
        String mealType = req.mealType().trim().toUpperCase(Locale.ROOT);
        if (!VALID_MEAL_TYPES.contains(mealType)) {
            throw new IllegalArgumentException("Meal type must be one of BREAKFAST, LUNCH, DINNER, SNACK.");
        }
        String title = normalizeRequired(req.title(), "Titolo pasto", 200);
        BigDecimal servingGrams = req.servingGrams() != null ? req.servingGrams() : new BigDecimal("100.0");
        if (servingGrams.compareTo(BigDecimal.ZERO) <= 0 || servingGrams.compareTo(MAX_GRAMS) > 0) {
            throw new IllegalArgumentException("Serving grams must be between 0 and 10000.");
        }

        target.setDayOfWeek(day);
        target.setMealType(mealType);
        target.setTitle(title);
        target.setRecipeId(req.recipeId());
        target.setServingGrams(servingGrams);
        target.setCaloriesKcal(optionalNonNegative(req.caloriesKcal(), "Calorie", MAX_CALORIES));
        target.setProteinG(optionalNonNegative(req.proteinG(), "Proteine", MAX_MACRO));
        target.setCarbsG(optionalNonNegative(req.carbsG(), "Carboidrati", MAX_MACRO));
        target.setFatG(optionalNonNegative(req.fatG(), "Grassi", MAX_MACRO));
        target.setIngredients(normalizeOptional(req.ingredients(), "Ingredienti", 1000));
        target.setNotes(normalizeOptional(req.notes(), "Note", 400));
    }

    private static String normalizeDay(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Day of week is required.");
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (!VALID_DAYS.contains(upper)) {
            throw new IllegalArgumentException("Day of week must be MONDAY..SUNDAY.");
        }
        return upper;
    }

    private static int mealOrder(String mealType) {
        int idx = MEAL_TYPES.indexOf(mealType);
        return idx >= 0 ? idx : 99;
    }

    private static void collectIngredients(String raw, Map<String, Integer> counts) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        String[] parts = raw.split("[,\\n;]+");
        for (String p : parts) {
            String item = p.trim();
            if (!item.isEmpty()) {
                counts.merge(item, 1, Integer::sum);
            }
        }
    }

    private static LocalDate extractRenphoDate(Map<String, Object> row) {
        for (String key : List.of("date", "timestamp", "created_at", "measurementDate")) {
            Object val = row.get(key);
            if (val instanceof Number num) {
                long epoch = num.longValue();
                Instant instant = epoch > 10_000_000_000L ? Instant.ofEpochMilli(epoch) : Instant.ofEpochSecond(epoch);
                return instant.atZone(ZoneId.systemDefault()).toLocalDate();
            }
            if (val instanceof String s && !s.isBlank()) {
                String trimmed = s.trim();
                try {
                    if (trimmed.length() == 10) {
                        return LocalDate.parse(trimmed);
                    }
                    return OffsetDateTime.parse(trimmed).toLocalDate();
                } catch (Exception ignored) {
                    if (trimmed.length() >= 10) {
                        try {
                            return LocalDate.parse(trimmed.substring(0, 10));
                        } catch (Exception ignored2) {
                            // Try next candidate
                        }
                    }
                }
            }
        }
        return null;
    }

    private static Double extractRenphoWeight(Map<String, Object> row) {
        for (String key : List.of("weight", "weightKg", "weight_kg")) {
            Object val = row.get(key);
            if (val instanceof Number n) {
                return n.doubleValue();
            }
        }
        return null;
    }

    private static BigDecimal scaleValue(BigDecimal base, BigDecimal factor) {
        return base.multiply(factor).setScale(1, RoundingMode.HALF_UP);
    }

    private static BigDecimal zeroIfNull(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }

    private static BigDecimal requireNonNegative(BigDecimal val, String field, BigDecimal max) {
        if (val == null) {
            throw new IllegalArgumentException(field + " is required.");
        }
        if (val.compareTo(BigDecimal.ZERO) < 0 || val.compareTo(max) > 0) {
            throw new IllegalArgumentException(field + " must be between 0 and " + max + ".");
        }
        return val;
    }

    private static BigDecimal optionalNonNegative(BigDecimal val, String field, BigDecimal max) {
        if (val == null) {
            return BigDecimal.ZERO;
        }
        if (val.compareTo(BigDecimal.ZERO) < 0 || val.compareTo(max) > 0) {
            throw new IllegalArgumentException(field + " must be between 0 and " + max + ".");
        }
        return val;
    }

    private static String normalizeRequired(String raw, String field, int maxLen) {
        String val = normalizeOptional(raw, field, maxLen);
        if (val == null) {
            throw new IllegalArgumentException(field + " is required.");
        }
        return val;
    }

    private static String normalizeOptional(String raw, String field, int maxLen) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLen) {
            throw new IllegalArgumentException(field + " cannot exceed " + maxLen + " characters.");
        }
        return trimmed;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    public static class NutritionResourceNotFoundException extends RuntimeException {
        public NutritionResourceNotFoundException(String message) {
            super(message);
        }
    }
}
