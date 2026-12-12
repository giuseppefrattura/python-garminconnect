package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.dto.FoodLogEntryRequest;
import it.giuseppefrattura.garminservice.dto.FoodSearchResultDto;
import it.giuseppefrattura.garminservice.dto.NutritionGoalRequest;
import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import it.giuseppefrattura.garminservice.model.NutritionGoal;
import it.giuseppefrattura.garminservice.service.NutritionDiaryService;
import it.giuseppefrattura.garminservice.service.NutritionDiaryService.NutritionEntryNotFoundException;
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
 * REST endpoints for the daily nutrition diary, calorie/macro goals, and Open Food Facts lookups.
 */
@RestController
@RequestMapping("/api/nutrition")
public class NutritionDiaryController {

    private final NutritionDiaryService service;

    public NutritionDiaryController(NutritionDiaryService service) {
        this.service = service;
    }

    @GetMapping("/daily")
    public ResponseEntity<Map<String, Object>> getDailySummary(
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(service.getDailySummary(date));
    }

    @GetMapping("/trend")
    public ResponseEntity<List<Map<String, Object>>> getTrend(
            @RequestParam(value = "days", defaultValue = "14") int days) {
        return ResponseEntity.ok(service.getDailyTrend(days));
    }

    @PostMapping("/entries")
    public ResponseEntity<FoodLogEntry> addEntry(@RequestBody FoodLogEntryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addEntry(request));
    }

    @PutMapping("/entries/{id}")
    public ResponseEntity<FoodLogEntry> updateEntry(
            @PathVariable Long id,
            @RequestBody FoodLogEntryRequest request) {
        return ResponseEntity.ok(service.updateEntry(id, request));
    }

    @DeleteMapping("/entries/{id}")
    public ResponseEntity<Void> deleteEntry(@PathVariable Long id) {
        service.deleteEntry(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/goals")
    public ResponseEntity<NutritionGoal> saveGoal(@RequestBody NutritionGoalRequest request) {
        return ResponseEntity.ok(service.saveGoal(request));
    }

    @GetMapping("/search")
    public ResponseEntity<List<FoodSearchResultDto>> search(@RequestParam("q") String query) {
        return ResponseEntity.ok(service.searchFoods(query));
    }

    @GetMapping("/barcode/{code}")
    public ResponseEntity<?> lookupBarcode(@PathVariable("code") String code) {
        return service.lookupBarcode(code)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("status", "error", "detail", "Product not found")));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }

    @ExceptionHandler(NutritionEntryNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(NutritionEntryNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }
}
