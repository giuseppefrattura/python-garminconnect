package it.giuseppefrattura.garminservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload for creating or updating a body circumference and checkup entry.
 */
public record BodyMeasurementRequest(
        LocalDate measurementDate,
        BigDecimal armCm,
        BigDecimal chestCm,
        BigDecimal abdomenCm,
        BigDecimal hipsCm,
        BigDecimal upperThighCm,
        BigDecimal midThighCm,
        BigDecimal calfCm,
        BigDecimal weightKg,
        String bloodPressure,
        String checkupTime,
        String notes
) {
}
