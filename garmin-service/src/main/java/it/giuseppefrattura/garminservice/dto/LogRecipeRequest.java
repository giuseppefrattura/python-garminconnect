package it.giuseppefrattura.garminservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload to log a saved recipe directly into the daily food diary.
 */
public record LogRecipeRequest(
        LocalDate entryDate,
        String mealType,
        BigDecimal servingsCount
) {
}
