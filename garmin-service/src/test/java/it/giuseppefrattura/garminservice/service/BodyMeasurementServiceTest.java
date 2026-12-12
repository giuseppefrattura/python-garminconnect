package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.dto.BodyMeasurementRequest;
import it.giuseppefrattura.garminservice.model.BodyMeasurement;
import it.giuseppefrattura.garminservice.repository.BodyMeasurementRepository;
import it.giuseppefrattura.garminservice.service.BodyMeasurementService.DuplicateMeasurementDateException;
import it.giuseppefrattura.garminservice.service.BodyMeasurementService.MeasurementNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BodyMeasurementServiceTest {

    private BodyMeasurementRepository repository;
    private BodyMeasurementService service;

    @BeforeEach
    void setUp() {
        repository = mock(BodyMeasurementRepository.class);
        service = new BodyMeasurementService(repository);
    }

    @Test
    void getAllOrderedByDateDelegatesToRepository() {
        BodyMeasurement m = sampleEntity(1L, LocalDate.of(2026, 12, 1));
        when(repository.findAllByOrderByMeasurementDateAsc()).thenReturn(List.of(m));

        List<BodyMeasurement> result = service.getAllOrderedByDate();

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getId());
    }

    @Test
    void createSavesValidMeasurementAndTrimsOptionalStrings() {
        LocalDate date = LocalDate.of(2026, 12, 10);
        when(repository.findByMeasurementDate(date)).thenReturn(Optional.empty());
        when(repository.save(any(BodyMeasurement.class))).thenAnswer(inv -> {
            BodyMeasurement saved = inv.getArgument(0);
            saved.setId(42L);
            return saved;
        });

        BodyMeasurementRequest req = new BodyMeasurementRequest(
                date,
                new BigDecimal("31.0"),
                new BigDecimal("95.0"),
                new BigDecimal("85.5"),
                new BigDecimal("92.0"),
                new BigDecimal("56.0"),
                new BigDecimal("51.5"),
                new BigDecimal("37.0"),
                new BigDecimal("75.000"),
                " 120/80 ",
                " 10:00 ",
                "  Controllo mensile  "
        );

        BodyMeasurement saved = service.create(req);

        assertEquals(42L, saved.getId());
        assertEquals("120/80", saved.getBloodPressure());
        assertEquals("10:00", saved.getCheckupTime());
        assertEquals("Controllo mensile", saved.getNotes());
        assertEquals(new BigDecimal("75.000"), saved.getWeightKg());
    }

    @Test
    void createThrowsConflictOnDuplicateDate() {
        LocalDate date = LocalDate.of(2026, 12, 10);
        when(repository.findByMeasurementDate(date)).thenReturn(Optional.of(sampleEntity(1L, date)));

        BodyMeasurementRequest req = validRequest(date);

        assertThrows(DuplicateMeasurementDateException.class, () -> service.create(req));
        verify(repository, never()).save(any());
    }

    @Test
    void updateUpdatesExistingEntryAndChecksDateCollisions() {
        LocalDate originalDate = LocalDate.of(2026, 12, 1);
        LocalDate newDate = LocalDate.of(2026, 12, 5);
        BodyMeasurement existing = sampleEntity(10L, originalDate);

        when(repository.findById(10L)).thenReturn(Optional.of(existing));
        when(repository.findByMeasurementDate(newDate)).thenReturn(Optional.empty());
        when(repository.save(any(BodyMeasurement.class))).thenAnswer(inv -> inv.getArgument(0));

        BodyMeasurement updated = service.update(10L, validRequest(newDate));

        assertEquals(newDate, updated.getMeasurementDate());
        assertEquals(new BigDecimal("30.5"), updated.getArmCm());

        when(repository.findByMeasurementDate(newDate)).thenReturn(Optional.of(sampleEntity(99L, newDate)));
        assertThrows(DuplicateMeasurementDateException.class, () -> service.update(10L, validRequest(newDate)));

        when(repository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(MeasurementNotFoundException.class, () -> service.update(404L, validRequest(newDate)));
    }

    @Test
    void deleteRemovesExistingOrThrowsNotFound() {
        when(repository.existsById(5L)).thenReturn(true);
        service.delete(5L);
        verify(repository).deleteById(5L);

        when(repository.existsById(999L)).thenReturn(false);
        assertThrows(MeasurementNotFoundException.class, () -> service.delete(999L));
    }

    @Test
    void validationRejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> service.create(null));

        BodyMeasurementRequest missingDate = new BodyMeasurementRequest(
                null, new BigDecimal("31.0"), null, null, null, null, null, null, null, null, null, null);
        assertThrows(IllegalArgumentException.class, () -> service.create(missingDate));

        LocalDate date = LocalDate.of(2026, 12, 10);
        when(repository.findByMeasurementDate(date)).thenReturn(Optional.empty());

        BodyMeasurementRequest negativeArm = new BodyMeasurementRequest(
                date, new BigDecimal("-5.0"), null, null, null, null, null, null, null, null, null, null);
        assertThrows(IllegalArgumentException.class, () -> service.create(negativeArm));

        BodyMeasurementRequest tooBigChest = new BodyMeasurementRequest(
                date, null, new BigDecimal("350.0"), null, null, null, null, null, null, null, null, null);
        assertThrows(IllegalArgumentException.class, () -> service.create(tooBigChest));

        BodyMeasurementRequest invalidWeight = new BodyMeasurementRequest(
                date, null, null, null, null, null, null, null, new BigDecimal("450.0"), null, null, null);
        assertThrows(IllegalArgumentException.class, () -> service.create(invalidWeight));

        BodyMeasurementRequest emptyMetrics = new BodyMeasurementRequest(
                date, null, null, null, null, null, null, null, null, "  ", "09:30", "  ");
        assertThrows(IllegalArgumentException.class, () -> service.create(emptyMetrics));
    }

    private static BodyMeasurement sampleEntity(Long id, LocalDate date) {
        BodyMeasurement m = new BodyMeasurement();
        m.setId(id);
        m.setMeasurementDate(date);
        m.setArmCm(new BigDecimal("31.0"));
        return m;
    }

    private static BodyMeasurementRequest validRequest(LocalDate date) {
        return new BodyMeasurementRequest(
                date,
                new BigDecimal("30.5"),
                new BigDecimal("94.0"),
                new BigDecimal("84.5"),
                new BigDecimal("91.0"),
                new BigDecimal("55.0"),
                new BigDecimal("50.5"),
                new BigDecimal("36.5"),
                new BigDecimal("74.500"),
                "120/80",
                "10:00",
                "Controllo"
        );
    }
}
