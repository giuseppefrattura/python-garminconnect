package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.model.FitnessChallenge;
import it.giuseppefrattura.garminservice.model.GymMachine;
import it.giuseppefrattura.garminservice.service.TrainingCatalogService;
import it.giuseppefrattura.garminservice.service.TrainingCatalogService.CatalogResourceNotFoundException;
import it.giuseppefrattura.garminservice.service.TrainingCatalogService.ChallengeRequest;
import it.giuseppefrattura.garminservice.service.TrainingCatalogService.ExerciseEntry;
import it.giuseppefrattura.garminservice.service.TrainingCatalogService.MachineRequest;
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
 * REST endpoints for searchable exercise catalog, gym machines, Open-Meteo weather, and fitness challenges.
 */
@RestController
@RequestMapping("/api/training")
public class TrainingCatalogController {

    private final TrainingCatalogService service;

    public TrainingCatalogController(TrainingCatalogService service) {
        this.service = service;
    }

    @GetMapping("/exercises")
    public ResponseEntity<List<ExerciseEntry>> getExercises(
            @RequestParam(value = "muscleGroup", required = false) String muscleGroup,
            @RequestParam(value = "q", required = false) String query) {
        return ResponseEntity.ok(service.searchExerciseLibrary(muscleGroup, query));
    }

    @GetMapping("/machines")
    public ResponseEntity<List<GymMachine>> getMachines() {
        return ResponseEntity.ok(service.getMachines());
    }

    @PostMapping("/machines")
    public ResponseEntity<GymMachine> createMachine(@RequestBody MachineRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createMachine(req));
    }

    @PutMapping("/machines/{id}")
    public ResponseEntity<GymMachine> updateMachine(@PathVariable Long id, @RequestBody MachineRequest req) {
        return ResponseEntity.ok(service.updateMachine(id, req));
    }

    @DeleteMapping("/machines/{id}")
    public ResponseEntity<Void> deleteMachine(@PathVariable Long id) {
        service.deleteMachine(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/challenges")
    public ResponseEntity<List<Map<String, Object>>> getChallenges() {
        return ResponseEntity.ok(service.getChallenges());
    }

    @PostMapping("/challenges")
    public ResponseEntity<FitnessChallenge> createChallenge(@RequestBody ChallengeRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createChallenge(req));
    }

    @PutMapping("/challenges/{id}")
    public ResponseEntity<FitnessChallenge> updateChallenge(@PathVariable Long id, @RequestBody ChallengeRequest req) {
        return ResponseEntity.ok(service.updateChallenge(id, req));
    }

    @PostMapping("/challenges/{id}/progress")
    public ResponseEntity<FitnessChallenge> addChallengeProgress(
            @PathVariable Long id,
            @RequestParam("delta") BigDecimal delta) {
        return ResponseEntity.ok(service.addChallengeProgress(id, delta));
    }

    @DeleteMapping("/challenges/{id}")
    public ResponseEntity<Void> deleteChallenge(@PathVariable Long id) {
        service.deleteChallenge(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/weather")
    public ResponseEntity<Map<String, Object>> getWeather(
            @RequestParam("lat") double lat,
            @RequestParam("lon") double lon,
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(service.getWeather(lat, lon, date));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }

    @ExceptionHandler(CatalogResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(CatalogResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }
}
