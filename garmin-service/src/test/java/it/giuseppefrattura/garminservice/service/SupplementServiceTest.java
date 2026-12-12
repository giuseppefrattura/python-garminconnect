package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.dto.SupplementLogRequest;
import it.giuseppefrattura.garminservice.dto.SupplementRequest;
import it.giuseppefrattura.garminservice.model.Supplement;
import it.giuseppefrattura.garminservice.model.SupplementLog;
import it.giuseppefrattura.garminservice.repository.SupplementLogRepository;
import it.giuseppefrattura.garminservice.repository.SupplementRepository;
import it.giuseppefrattura.garminservice.service.SupplementService.SupplementNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SupplementServiceTest {

    private SupplementRepository supplementRepository;
    private SupplementLogRepository logRepository;
    private SupplementService service;

    @BeforeEach
    void setUp() {
        supplementRepository = mock(SupplementRepository.class);
        logRepository = mock(SupplementLogRepository.class);
        service = new SupplementService(supplementRepository, logRepository);
    }

    @Test
    @SuppressWarnings("unchecked")
    void getDailyOverviewComputesTodayAndSevenDayAdherence() {
        LocalDate date = LocalDate.of(2026, 12, 11);
        Supplement creatine = makeSupplement(1L, "Creatina", "5.00", "g", "POST_WORKOUT", 1, true);
        Supplement magnesium = makeSupplement(2L, "Magnesio", "300.00", "mg", "EVENING", 1, true);

        SupplementLog log1 = makeLog(10L, 1L, date, "18:30", "5.00", "g");
        SupplementLog logPrev = makeLog(11L, 1L, date.minusDays(1), "19:00", "5.00", "g");

        when(supplementRepository.findAllByOrderByActiveDescNameAsc()).thenReturn(List.of(creatine, magnesium));
        when(logRepository.findByLogDateOrderByCreatedAtAsc(date)).thenReturn(List.of(log1));
        when(logRepository.findByLogDateBetweenOrderByLogDateAscCreatedAtAsc(date.minusDays(6), date))
                .thenReturn(List.of(log1, logPrev));

        Map<String, Object> overview = service.getDailyOverview(date);

        Map<String, Object> stats = (Map<String, Object>) overview.get("stats");
        assertEquals(2, stats.get("activeCount"));
        assertEquals(1, stats.get("completedActiveCount"));
        assertEquals(50, stats.get("adherencePct"));
        assertEquals(1, stats.get("totalDosesToday"));
        assertEquals(14, stats.get("adherence7dPct")); // 2 achieved / 14 total

        List<Map<String, Object>> supps = (List<Map<String, Object>>) overview.get("supplements");
        assertEquals(true, supps.get(0).get("completedToday"));
        assertEquals(false, supps.get(1).get("completedToday"));

        List<Map<String, Object>> logs = (List<Map<String, Object>>) overview.get("logs");
        assertEquals("Creatina", logs.get(0).get("supplementName"));
    }

    @Test
    void crudAndIntakeLoggingValidateInputsAndApplyDefaults() {
        when(supplementRepository.save(any(Supplement.class))).thenAnswer(inv -> {
            Supplement s = inv.getArgument(0);
            if (s.getId() == null) s.setId(5L);
            return s;
        });

        Supplement created = service.createSupplement(new SupplementRequest(
                " Creatina Monoidrato ", "Optimum", new BigDecimal("5"), "g", "post_workout", 1, true, "Dopo allenamento"));
        assertEquals(5L, created.getId());
        assertEquals("Creatina Monoidrato", created.getName());
        assertEquals("POST_WORKOUT", created.getTiming());

        when(supplementRepository.findById(5L)).thenReturn(Optional.of(created));
        when(logRepository.save(any(SupplementLog.class))).thenAnswer(inv -> {
            SupplementLog l = inv.getArgument(0);
            l.setId(20L);
            return l;
        });

        SupplementLog intake = service.logIntake(new SupplementLogRequest(5L, LocalDate.of(2026, 12, 11), null, null, null, null));
        assertEquals(20L, intake.getId());
        assertEquals(new BigDecimal("5"), intake.getDosageAmount());
        assertEquals("g", intake.getDosageUnit());
        assertNotNull(intake.getTakenTime());

        assertThrows(IllegalArgumentException.class, () -> service.createSupplement(
                new SupplementRequest("", null, new BigDecimal("5"), "g", "MORNING", 1, true, null)));
        assertThrows(IllegalArgumentException.class, () -> service.createSupplement(
                new SupplementRequest("Test", null, new BigDecimal("-1"), "g", "MORNING", 1, true, null)));
        assertThrows(IllegalArgumentException.class, () -> service.createSupplement(
                new SupplementRequest("Test", null, new BigDecimal("5"), "g", "INVALID", 1, true, null)));

        when(supplementRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(SupplementNotFoundException.class, () -> service.logIntake(
                new SupplementLogRequest(99L, null, null, null, null, null)));

        when(supplementRepository.existsById(5L)).thenReturn(true);
        service.deleteSupplement(5L);
        verify(logRepository).deleteBySupplementId(5L);
        verify(supplementRepository).deleteById(5L);
    }

    private static Supplement makeSupplement(Long id, String name, String amount, String unit, String timing, int doses, boolean active) {
        Supplement s = new Supplement();
        s.setId(id);
        s.setName(name);
        s.setDosageAmount(new BigDecimal(amount));
        s.setDosageUnit(unit);
        s.setTiming(timing);
        s.setDailyTargetDoses(doses);
        s.setActive(active);
        return s;
    }

    private static SupplementLog makeLog(Long id, Long suppId, LocalDate date, String time, String amount, String unit) {
        SupplementLog l = new SupplementLog();
        l.setId(id);
        l.setSupplementId(suppId);
        l.setLogDate(date);
        l.setTakenTime(time);
        l.setDosageAmount(new BigDecimal(amount));
        l.setDosageUnit(unit);
        return l;
    }
}
