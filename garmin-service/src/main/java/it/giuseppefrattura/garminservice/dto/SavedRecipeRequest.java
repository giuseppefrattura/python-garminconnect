package it.giuseppefrattura.garminservice.dto;

import java.math.BigDecimal;

/**
 * Request payload to create or update a saved recipe/meal template.
 */
public record SavedRecipeRequest(
        String name,
        String category,
        Integer servings,
        BigDecimal servingGrams,
        BigDecimal caloriesKcal,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        BigDecimal fiberG,
        String ingredients,
        String instructions,
        Boolean favorite
) {
}
