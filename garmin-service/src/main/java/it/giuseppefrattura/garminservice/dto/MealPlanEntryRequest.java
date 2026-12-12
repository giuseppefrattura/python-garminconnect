package it.giuseppefrattura.garminservice.dto;

import java.math.BigDecimal;

/**
 * Request payload to create or update a planned meal in the dynamic weekly plan.
 */
public record MealPlanEntryRequest(
        String dayOfWeek,
        String mealType,
        String title,
        Long recipeId,
        BigDecimal servingGrams,
        BigDecimal caloriesKcal,
        BigDecimal proteinG,
        BigDecimal carbsG,
        BigDecimal fatG,
        String ingredients,
        String notes
) {
}
