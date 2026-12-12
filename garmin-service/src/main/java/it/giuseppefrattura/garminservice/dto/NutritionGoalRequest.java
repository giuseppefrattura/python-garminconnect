package it.giuseppefrattura.garminservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload to save daily nutrition goals.
 */
public record NutritionGoalRequest(
        LocalDate effectiveDate,
        Integer caloriesKcal,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        BigDecimal fiberG,
        Integer waterMl
) {
}
