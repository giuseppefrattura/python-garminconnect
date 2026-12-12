package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.dto.BodyMeasurementRequest;
import it.giuseppefrattura.garminservice.model.BodyMeasurement;
import it.giuseppefrattura.garminservice.repository.BodyMeasurementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Business logic and validation for body circumference and checkup logs.
 */
@Service
public class BodyMeasurementService {

    private static final BigDecimal MAX_CIRCUMFERENCE_CM = new BigDecimal("300");
    private static final BigDecimal MAX_WEIGHT_KG = new BigDecimal("400");
    private static final int MAX_BLOOD_PRESSURE_LEN = 30;
    private static final int MAX_CHECKUP_TIME_LEN = 10;
    private static final int MAX_NOTES_LEN = 500;

    private final BodyMeasurementRepository repository;

    public BodyMeasurementService(BodyMeasurementRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<BodyMeasurement> getAllOrderedByDate() {
        return repository.findAllByOrderByMeasurementDateAsc();
    }

    @Transactional
    public BodyMeasurement create(BodyMeasurementRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Measurement payload is required.");
        }
        if (req.measurementDate() == null) {
            throw new IllegalArgumentException("Measurement date is required.");
        }
        repository.findByMeasurementDate(req.measurementDate()).ifPresent(existing -> {
            throw new DuplicateMeasurementDateException(
                    "A measurement already exists for date " + req.measurementDate());
        });

        BodyMeasurement entity = new BodyMeasurement();
        validateAndApply(entity, req);
        return repository.save(entity);
    }

    @Transactional
    public BodyMeasurement update(Long id, BodyMeasurementRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Measurement payload is required.");
        }
        BodyMeasurement existing = repository.findById(id)
                .orElseThrow(() -> new MeasurementNotFoundException("Measurement not found: " + id));
        if (req.measurementDate() == null) {
            throw new IllegalArgumentException("Measurement date is required.");
        }
        repository.findByMeasurementDate(req.measurementDate())
                .filter(other -> !Objects.equals(other.getId(), id))
                .ifPresent(other -> {
                    throw new DuplicateMeasurementDateException(
                            "A measurement already exists for date " + req.measurementDate());
                });

        validateAndApply(existing, req);
        return repository.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new MeasurementNotFoundException("Measurement not found: " + id);
        }
        repository.deleteById(id);
    }

    private void validateAndApply(BodyMeasurement target, BodyMeasurementRequest req) {
        validatePositiveRange(req.armCm(), "Braccio", MAX_CIRCUMFERENCE_CM);
        validatePositiveRange(req.chestCm(), "Torace", MAX_CIRCUMFERENCE_CM);
        validatePositiveRange(req.abdomenCm(), "Addome", MAX_CIRCUMFERENCE_CM);
        validatePositiveRange(req.hipsCm(), "Bacino", MAX_CIRCUMFERENCE_CM);
        validatePositiveRange(req.upperThighCm(), "1/3 sup. coscia", MAX_CIRCUMFERENCE_CM);
        validatePositiveRange(req.midThighCm(), "1/2 coscia", MAX_CIRCUMFERENCE_CM);
        validatePositiveRange(req.calfCm(), "1/2 polpaccio", MAX_CIRCUMFERENCE_CM);
        validatePositiveRange(req.weightKg(), "Peso", MAX_WEIGHT_KG);

        String bloodPressure = normalizeOptional(req.bloodPressure(), "P.A.", MAX_BLOOD_PRESSURE_LEN);
        String checkupTime = normalizeOptional(req.checkupTime(), "Ora visita", MAX_CHECKUP_TIME_LEN);
        String notes = normalizeOptional(req.notes(), "Note", MAX_NOTES_LEN);

        boolean hasAnyMetric = req.armCm() != null
                || req.chestCm() != null
                || req.abdomenCm() != null
                || req.hipsCm() != null
                || req.upperThighCm() != null
                || req.midThighCm() != null
                || req.calfCm() != null
                || req.weightKg() != null
                || bloodPressure != null
                || notes != null;
        if (!hasAnyMetric) {
            throw new IllegalArgumentException("At least one measurement, weight, blood pressure, or note is required.");
        }

        target.setMeasurementDate(req.measurementDate());
        target.setArmCm(req.armCm());
        target.setChestCm(req.chestCm());
        target.setAbdomenCm(req.abdomenCm());
        target.setHipsCm(req.hipsCm());
        target.setUpperThighCm(req.upperThighCm());
        target.setMidThighCm(req.midThighCm());
        target.setCalfCm(req.calfCm());
        target.setWeightKg(req.weightKg());
        target.setBloodPressure(bloodPressure);
        target.setCheckupTime(checkupTime);
        target.setNotes(notes);
    }

    private static void validatePositiveRange(BigDecimal value, String fieldName, BigDecimal max) {
        if (value == null) {
            return;
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0 || value.compareTo(max) > 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than 0 and at most " + max + ".");
        }
    }

    private static String normalizeOptional(String raw, String fieldName, int maxLength) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " cannot exceed " + maxLength + " characters.");
        }
        return trimmed;
    }

    public static class DuplicateMeasurementDateException extends RuntimeException {
        public DuplicateMeasurementDateException(String message) {
            super(message);
        }
    }

    public static class MeasurementNotFoundException extends RuntimeException {
        public MeasurementNotFoundException(String message) {
            super(message);
        }
    }
}
