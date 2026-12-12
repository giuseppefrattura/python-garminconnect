package it.giuseppefrattura.garminservice.dto;

import java.math.BigDecimal;

/**
 * Request payload for creating or updating a supplement in the catalog.
 */
public record SupplementRequest(
        String name,
        String brand,
        BigDecimal dosageAmount,
        String dosageUnit,
        String timing,
        Integer dailyTargetDoses,
        Boolean active,
        String notes
) {
}
