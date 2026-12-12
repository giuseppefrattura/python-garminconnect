package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.dto.LogRecipeRequest;
import it.giuseppefrattura.garminservice.dto.MealPlanEntryRequest;
import it.giuseppefrattura.garminservice.dto.SavedRecipeRequest;
import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import it.giuseppefrattura.garminservice.model.MealPlanEntry;
import it.giuseppefrattura.garminservice.model.SavedRecipe;
import it.giuseppefrattura.garminservice.service.NutritionAdvancedService;
import it.giuseppefrattura.garminservice.service.NutritionAdvancedService.NutritionResourceNotFoundException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints for saved recipes, editable weekly meal planning, and adaptive TDEE estimation.
 */
@RestController
@RequestMapping("/api/nutrition")
public class NutritionAdvancedController {

    private final NutritionAdvancedService service;

    public NutritionAdvancedController(NutritionAdvancedService service) {
        this.service = service;
    }

    @GetMapping("/recipes")
    public ResponseEntity<List<SavedRecipe>> getRecipes() {
        return ResponseEntity.ok(service.getAllRecipes());
    }

    @PostMapping("/recipes")
    public ResponseEntity<SavedRecipe> createRecipe(@RequestBody SavedRecipeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createRecipe(request));
    }

    @PutMapping("/recipes/{id}")
    public ResponseEntity<SavedRecipe> updateRecipe(
            @PathVariable Long id,
            @RequestBody SavedRecipeRequest request) {
        return ResponseEntity.ok(service.updateRecipe(id, request));
    }

    @DeleteMapping("/recipes/{id}")
    public ResponseEntity<Void> deleteRecipe(@PathVariable Long id) {
        service.deleteRecipe(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/recipes/{id}/log")
    public ResponseEntity<FoodLogEntry> logRecipe(
            @PathVariable Long id,
            @RequestBody(required = false) LogRecipeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.logRecipeToDiary(id, request));
    }

    @GetMapping("/meal-plan")
    public ResponseEntity<Map<String, Object>> getMealPlan() {
        return ResponseEntity.ok(service.getWeeklyMealPlan());
    }

    @PostMapping("/meal-plan")
    public ResponseEntity<MealPlanEntry> addMealPlanEntry(@RequestBody MealPlanEntryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addMealPlanEntry(request));
    }

    @PutMapping("/meal-plan/{id}")
    public ResponseEntity<MealPlanEntry> updateMealPlanEntry(
            @PathVariable Long id,
            @RequestBody MealPlanEntryRequest request) {
        return ResponseEntity.ok(service.updateMealPlanEntry(id, request));
    }

    @DeleteMapping("/meal-plan/{id}")
    public ResponseEntity<Void> deleteMealPlanEntry(@PathVariable Long id) {
        service.deleteMealPlanEntry(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/meal-plan/{dayOfWeek}/apply")
    public ResponseEntity<List<FoodLogEntry>> applyPlanDay(
            @PathVariable String dayOfWeek,
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.applyPlanDayToDiary(dayOfWeek, date));
    }

    @GetMapping("/adaptive-tdee")
    public ResponseEntity<Map<String, Object>> getAdaptiveTdee(
            @RequestParam(value = "days", defaultValue = "28") int days) {
        return ResponseEntity.ok(service.getAdaptiveTdee(days));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }

    @ExceptionHandler(NutritionResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(NutritionResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }
}
