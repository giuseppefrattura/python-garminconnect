package it.giuseppefrattura.garminservice.dto;

import java.math.BigDecimal;

/**
 * Normalized nutrition item returned by Open Food Facts search/barcode endpoints (values per 100g).
 */
public record FoodSearchResultDto(
        String foodName,
        String brand,
        String barcode,
        BigDecimal servingSizeGrams,
        BigDecimal caloriesPer100g,
        BigDecimal proteinPer100g,
        BigDecimal carbsPer100g,
        BigDecimal fatPer100g,
        BigDecimal fiberPer100g,
        BigDecimal sugarPer100g,
        BigDecimal sodiumMgPer100g,
        String allergens,
        String source
) {
}
