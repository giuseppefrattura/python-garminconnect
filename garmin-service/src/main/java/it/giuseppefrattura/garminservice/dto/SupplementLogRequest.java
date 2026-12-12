package it.giuseppefrattura.garminservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload for logging a supplement intake.
 */
public record SupplementLogRequest(
        Long supplementId,
        LocalDate logDate,
        String takenTime,
        BigDecimal dosageAmount,
        String dosageUnit,
        String notes
) {
}
