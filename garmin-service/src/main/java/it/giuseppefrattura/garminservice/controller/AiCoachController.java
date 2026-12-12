package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.model.AiChatMessage;
import it.giuseppefrattura.garminservice.service.AiCoachService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for the optional BYOK / local AI Coach and meal photo estimator.
 */
@RestController
@RequestMapping("/api/ai")
public class AiCoachController {

    private final AiCoachService service;

    public AiCoachController(AiCoachService service) {
        this.service = service;
    }

    public record ChatRequest(String message, String coachMode) {}

    public record MealPhotoRequest(String imageBase64, String mimeType, String hint) {}

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(service.getStatus());
    }

    @GetMapping("/history")
    public ResponseEntity<List<AiChatMessage>> getHistory() {
        return ResponseEntity.ok(service.getHistory());
    }

    @DeleteMapping("/history")
    public ResponseEntity<Void> clearHistory() {
        service.clearHistory();
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/chat")
    public ResponseEntity<Map<String, Object>> chat(@RequestBody ChatRequest req) {
        if (req == null) throw new IllegalArgumentException("Chat request is required.");
        return ResponseEntity.ok(service.chat(req.message(), req.coachMode()));
    }

    @PostMapping("/analyze-meal-photo")
    public ResponseEntity<Map<String, Object>> analyzeMealPhoto(@RequestBody MealPhotoRequest req) {
        if (req == null) throw new IllegalArgumentException("Photo request is required.");
        return ResponseEntity.ok(service.analyzeMealPhoto(req.imageBase64(), req.mimeType(), req.hint()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleUnconfigured(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", "error", "detail", ex.getMessage()));
    }
}
