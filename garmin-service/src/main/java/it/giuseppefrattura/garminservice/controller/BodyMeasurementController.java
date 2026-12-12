package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.dto.BodyMeasurementRequest;
import it.giuseppefrattura.garminservice.model.BodyMeasurement;
import it.giuseppefrattura.garminservice.service.BodyMeasurementService;
import it.giuseppefrattura.garminservice.service.BodyMeasurementService.DuplicateMeasurementDateException;
import it.giuseppefrattura.garminservice.service.BodyMeasurementService.MeasurementNotFoundException;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for body circumference, weight, and checkup measurements.
 */
@RestController
@RequestMapping("/api/measurements")
public class BodyMeasurementController {

    private final BodyMeasurementService service;

    public BodyMeasurementController(BodyMeasurementService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<BodyMeasurement>> getAll() {
        return ResponseEntity.ok(service.getAllOrderedByDate());
    }

    @PostMapping
    public ResponseEntity<BodyMeasurement> create(@RequestBody BodyMeasurementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BodyMeasurement> update(
            @PathVariable Long id,
            @RequestBody BodyMeasurementRequest request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }

    @ExceptionHandler(MeasurementNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(MeasurementNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }

    @ExceptionHandler(DuplicateMeasurementDateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(DuplicateMeasurementDateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }
}
