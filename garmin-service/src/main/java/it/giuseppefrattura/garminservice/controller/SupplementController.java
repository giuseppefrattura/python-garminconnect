package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.dto.SupplementLogRequest;
import it.giuseppefrattura.garminservice.dto.SupplementRequest;
import it.giuseppefrattura.garminservice.model.Supplement;
import it.giuseppefrattura.garminservice.model.SupplementLog;
import it.giuseppefrattura.garminservice.service.SupplementService;
import it.giuseppefrattura.garminservice.service.SupplementService.SupplementNotFoundException;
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
import java.util.Map;

/**
 * REST endpoints for supplement stack management and daily intake logging.
 */
@RestController
@RequestMapping("/api/supplements")
public class SupplementController {

    private final SupplementService service;

    public SupplementController(SupplementService service) {
        this.service = service;
    }

    @GetMapping("/daily")
    public ResponseEntity<Map<String, Object>> getDailyOverview(
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(service.getDailyOverview(date));
    }

    @PostMapping
    public ResponseEntity<Supplement> createSupplement(@RequestBody SupplementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createSupplement(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Supplement> updateSupplement(
            @PathVariable Long id,
            @RequestBody SupplementRequest request) {
        return ResponseEntity.ok(service.updateSupplement(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSupplement(@PathVariable Long id) {
        service.deleteSupplement(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logs")
    public ResponseEntity<SupplementLog> logIntake(@RequestBody SupplementLogRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.logIntake(request));
    }

    @DeleteMapping("/logs/{id}")
    public ResponseEntity<Void> deleteLog(@PathVariable Long id) {
        service.deleteLog(id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }

    @ExceptionHandler(SupplementNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(SupplementNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }
}
