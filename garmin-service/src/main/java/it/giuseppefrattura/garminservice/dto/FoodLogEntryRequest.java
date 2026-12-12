package it.giuseppefrattura.garminservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload to create or update a food log entry.
 */
public record FoodLogEntryRequest(
        LocalDate entryDate,
        String mealType,
        String foodName,
        String brand,
        String barcode,
        String source,
        BigDecimal servingGrams,
        BigDecimal caloriesKcal,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        BigDecimal fiberG,
        BigDecimal sugarG,
        BigDecimal sodiumMg,
        String allergens,
        String notes
) {
}
