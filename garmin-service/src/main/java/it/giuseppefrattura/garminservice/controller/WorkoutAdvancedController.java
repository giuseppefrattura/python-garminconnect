package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.model.StrengthWorkout;
import it.giuseppefrattura.garminservice.service.WorkoutAdvancedService;
import it.giuseppefrattura.garminservice.service.WorkoutAdvancedService.ManualWorkoutRequest;
import it.giuseppefrattura.garminservice.service.WorkoutAdvancedService.PlateInventoryRequest;
import it.giuseppefrattura.garminservice.service.WorkoutAdvancedService.WorkoutPresetRequest;
import it.giuseppefrattura.garminservice.service.WorkoutAdvancedService.WorkoutResourceNotFoundException;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints for manual strength logging, reusable workout presets, and plate inventory calculator.
 */
@RestController
@RequestMapping("/api/workouts/advanced")
public class WorkoutAdvancedController {

    private final WorkoutAdvancedService service;

    public WorkoutAdvancedController(WorkoutAdvancedService service) {
        this.service = service;
    }

    @PostMapping("/manual")
    public ResponseEntity<StrengthWorkout> logManual(@RequestBody ManualWorkoutRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.logManualWorkout(req));
    }

    @GetMapping("/presets")
    public ResponseEntity<List<Map<String, Object>>> getPresets() {
        return ResponseEntity.ok(service.getAllPresets());
    }

    @PostMapping("/presets")
    public ResponseEntity<Map<String, Object>> createPreset(@RequestBody WorkoutPresetRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createPreset(req));
    }

    @PutMapping("/presets/{id}")
    public ResponseEntity<Map<String, Object>> updatePreset(@PathVariable Long id, @RequestBody WorkoutPresetRequest req) {
        return ResponseEntity.ok(service.updatePreset(id, req));
    }

    @DeleteMapping("/presets/{id}")
    public ResponseEntity<Void> deletePreset(@PathVariable Long id) {
        service.deletePreset(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/presets/{id}/log")
    public ResponseEntity<StrengthWorkout> logPreset(
            @PathVariable Long id,
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.logPresetAsWorkout(id, date));
    }

    @GetMapping("/plates")
    public ResponseEntity<Map<String, Object>> getPlates() {
        return ResponseEntity.ok(service.getPlateInventory());
    }

    @PutMapping("/plates")
    public ResponseEntity<Map<String, Object>> savePlates(@RequestBody PlateInventoryRequest req) {
        return ResponseEntity.ok(service.savePlateInventory(req));
    }

    @GetMapping("/plates/calculate")
    public ResponseEntity<Map<String, Object>> calculatePlates(@RequestParam("targetKg") BigDecimal targetKg) {
        return ResponseEntity.ok(service.calculatePlates(targetKg));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }

    @ExceptionHandler(WorkoutResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(WorkoutResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }
}
