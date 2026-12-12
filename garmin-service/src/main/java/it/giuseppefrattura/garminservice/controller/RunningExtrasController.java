package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.model.RunningGoal;
import it.giuseppefrattura.garminservice.model.RunningShoe;
import it.giuseppefrattura.garminservice.model.Vo2MaxLog;
import it.giuseppefrattura.garminservice.service.RunningExtrasService;
import it.giuseppefrattura.garminservice.service.RunningExtrasService.GoalRequest;
import it.giuseppefrattura.garminservice.service.RunningExtrasService.RunningResourceNotFoundException;
import it.giuseppefrattura.garminservice.service.RunningExtrasService.ShoeRequest;
import it.giuseppefrattura.garminservice.service.RunningExtrasService.Vo2Request;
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
import java.util.Map;

/**
 * REST endpoints for running shoes, weekly/monthly running goals, and VO2 Max history.
 */
@RestController
@RequestMapping("/api/running/extras")
public class RunningExtrasController {

    private final RunningExtrasService service;

    public RunningExtrasController(RunningExtrasService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> overview() {
        return ResponseEntity.ok(service.getOverview());
    }

    @PostMapping("/shoes")
    public ResponseEntity<RunningShoe> createShoe(@RequestBody ShoeRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createShoe(req));
    }

    @PutMapping("/shoes/{id}")
    public ResponseEntity<RunningShoe> updateShoe(@PathVariable Long id, @RequestBody ShoeRequest req) {
        return ResponseEntity.ok(service.updateShoe(id, req));
    }

    @PostMapping("/shoes/{id}/add-km")
    public ResponseEntity<RunningShoe> addShoeKm(@PathVariable Long id, @RequestParam("km") BigDecimal km) {
        return ResponseEntity.ok(service.addShoeKm(id, km));
    }

    @DeleteMapping("/shoes/{id}")
    public ResponseEntity<Void> deleteShoe(@PathVariable Long id) {
        service.deleteShoe(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/goals")
    public ResponseEntity<RunningGoal> createGoal(@RequestBody GoalRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createGoal(req));
    }

    @PutMapping("/goals/{id}")
    public ResponseEntity<RunningGoal> updateGoal(@PathVariable Long id, @RequestBody GoalRequest req) {
        return ResponseEntity.ok(service.updateGoal(id, req));
    }

    @DeleteMapping("/goals/{id}")
    public ResponseEntity<Void> deleteGoal(@PathVariable Long id) {
        service.deleteGoal(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/vo2")
    public ResponseEntity<Vo2MaxLog> addVo2(@RequestBody Vo2Request req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addVo2Log(req));
    }

    @DeleteMapping("/vo2/{id}")
    public ResponseEntity<Void> deleteVo2(@PathVariable Long id) {
        service.deleteVo2Log(id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }

    @ExceptionHandler(RunningResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(RunningResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }
}
