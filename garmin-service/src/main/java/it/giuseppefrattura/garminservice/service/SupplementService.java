package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.dto.SupplementLogRequest;
import it.giuseppefrattura.garminservice.dto.SupplementRequest;
import it.giuseppefrattura.garminservice.model.Supplement;
import it.giuseppefrattura.garminservice.model.SupplementLog;
import it.giuseppefrattura.garminservice.repository.SupplementLogRepository;
import it.giuseppefrattura.garminservice.repository.SupplementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Business logic for managing supplements and daily intake adherence logs.
 */
@Service
public class SupplementService {

    private static final Set<String> VALID_TIMINGS = Set.of(
            "MORNING", "PRE_WORKOUT", "POST_WORKOUT", "WITH_MEAL", "EVENING", "ANYTIME"
    );
    private static final BigDecimal MAX_DOSAGE = new BigDecimal("100000");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final SupplementRepository supplementRepository;
    private final SupplementLogRepository logRepository;

    public SupplementService(
            SupplementRepository supplementRepository,
            SupplementLogRepository logRepository) {
        this.supplementRepository = supplementRepository;
        this.logRepository = logRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDailyOverview(LocalDate requestedDate) {
        LocalDate targetDate = requestedDate != null ? requestedDate : LocalDate.now();
        List<Supplement> supplements = supplementRepository.findAllByOrderByActiveDescNameAsc();
        List<SupplementLog> dayLogs = logRepository.findByLogDateOrderByCreatedAtAsc(targetDate);
        List<SupplementLog> weekLogs = logRepository.findByLogDateBetweenOrderByLogDateAscCreatedAtAsc(
                targetDate.minusDays(6), targetDate);

        Map<Long, Supplement> byId = supplements.stream()
                .collect(Collectors.toMap(Supplement::getId, s -> s));

        Map<Long, Long> countsToday = dayLogs.stream()
                .collect(Collectors.groupingBy(SupplementLog::getSupplementId, Collectors.counting()));

        int activeCount = 0;
        int completedActiveCount = 0;
        int activeDailyTargetSum = 0;

        List<Map<String, Object>> supplementViews = supplements.stream().map(s -> {
            int taken = countsToday.getOrDefault(s.getId(), 0L).intValue();
            int target = s.getDailyTargetDoses() != null ? s.getDailyTargetDoses() : 1;
            boolean completed = taken >= target;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", s.getId());
            row.put("name", s.getName());
            row.put("brand", s.getBrand());
            row.put("dosageAmount", s.getDosageAmount());
            row.put("dosageUnit", s.getDosageUnit());
            row.put("timing", s.getTiming());
            row.put("dailyTargetDoses", target);
            row.put("active", Boolean.TRUE.equals(s.getActive()));
            row.put("notes", s.getNotes());
            row.put("takenCountToday", taken);
            row.put("completedToday", completed);
            return row;
        }).toList();

        for (Supplement s : supplements) {
            if (Boolean.TRUE.equals(s.getActive())) {
                activeCount++;
                int target = s.getDailyTargetDoses() != null ? s.getDailyTargetDoses() : 1;
                activeDailyTargetSum += target;
                int taken = countsToday.getOrDefault(s.getId(), 0L).intValue();
                if (taken >= target) {
                    completedActiveCount++;
                }
            }
        }

        int adherencePct = activeCount == 0
                ? 0
                : (int) Math.round((completedActiveCount * 100.0) / activeCount);

        // 7-day adherence across active supplements (capped per day per supplement)
        int adherence7dPct = 0;
        if (activeDailyTargetSum > 0) {
            int totalPossible7d = activeDailyTargetSum * 7;
            Map<LocalDate, Map<Long, Long>> weekByDay = weekLogs.stream()
                    .collect(Collectors.groupingBy(
                            SupplementLog::getLogDate,
                            Collectors.groupingBy(SupplementLog::getSupplementId, Collectors.counting())
                    ));
            int achieved = 0;
            for (int d = 0; d < 7; d++) {
                LocalDate day = targetDate.minusDays(d);
                Map<Long, Long> perSupp = weekByDay.getOrDefault(day, Map.of());
                for (Supplement s : supplements) {
                    if (Boolean.TRUE.equals(s.getActive())) {
                        int target = s.getDailyTargetDoses() != null ? s.getDailyTargetDoses() : 1;
                        int taken = perSupp.getOrDefault(s.getId(), 0L).intValue();
                        achieved += Math.min(taken, target);
                    }
                }
            }
            adherence7dPct = (int) Math.round((achieved * 100.0) / totalPossible7d);
        }

        List<Map<String, Object>> logViews = dayLogs.stream().map(log -> {
            Supplement parent = byId.get(log.getSupplementId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", log.getId());
            item.put("supplementId", log.getSupplementId());
            item.put("supplementName", parent != null ? parent.getName() : "Integratore #" + log.getSupplementId());
            item.put("supplementBrand", parent != null ? parent.getBrand() : null);
            item.put("logDate", log.getLogDate());
            item.put("takenTime", log.getTakenTime());
            item.put("dosageAmount", log.getDosageAmount());
            item.put("dosageUnit", log.getDosageUnit());
            item.put("notes", log.getNotes());
            return item;
        }).toList();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("activeCount", activeCount);
        stats.put("completedActiveCount", completedActiveCount);
        stats.put("adherencePct", adherencePct);
        stats.put("totalDosesToday", dayLogs.size());
        stats.put("adherence7dPct", adherence7dPct);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", targetDate);
        result.put("supplements", supplementViews);
        result.put("logs", logViews);
        result.put("stats", stats);
        return result;
    }

    @Transactional
    public Supplement createSupplement(SupplementRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Supplement payload is required.");
        }
        Supplement entity = new Supplement();
        validateAndApplySupplement(entity, req);
        return supplementRepository.save(entity);
    }

    @Transactional
    public Supplement updateSupplement(Long id, SupplementRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Supplement payload is required.");
        }
        Supplement existing = supplementRepository.findById(id)
                .orElseThrow(() -> new SupplementNotFoundException("Supplement not found: " + id));
        validateAndApplySupplement(existing, req);
        return supplementRepository.save(existing);
    }

    @Transactional
    public void deleteSupplement(Long id) {
        if (!supplementRepository.existsById(id)) {
            throw new SupplementNotFoundException("Supplement not found: " + id);
        }
        logRepository.deleteBySupplementId(id);
        supplementRepository.deleteById(id);
    }

    @Transactional
    public SupplementLog logIntake(SupplementLogRequest req) {
        if (req == null || req.supplementId() == null) {
            throw new IllegalArgumentException("Supplement ID is required.");
        }
        Supplement supplement = supplementRepository.findById(req.supplementId())
                .orElseThrow(() -> new SupplementNotFoundException("Supplement not found: " + req.supplementId()));

        BigDecimal dosageAmount = req.dosageAmount() != null ? req.dosageAmount() : supplement.getDosageAmount();
        validatePositiveDosage(dosageAmount);

        String dosageUnit = normalizeOptional(req.dosageUnit(), "Unità dose", 20);
        if (dosageUnit == null) {
            dosageUnit = supplement.getDosageUnit();
        }

        String takenTime = normalizeOptional(req.takenTime(), "Ora assunzione", 10);
        if (takenTime == null) {
            takenTime = LocalTime.now().format(TIME_FMT);
        }

        SupplementLog log = new SupplementLog();
        log.setSupplementId(supplement.getId());
        log.setLogDate(req.logDate() != null ? req.logDate() : LocalDate.now());
        log.setTakenTime(takenTime);
        log.setDosageAmount(dosageAmount);
        log.setDosageUnit(dosageUnit);
        log.setNotes(normalizeOptional(req.notes(), "Note", 300));
        return logRepository.save(log);
    }

    @Transactional
    public void deleteLog(Long id) {
        if (!logRepository.existsById(id)) {
            throw new SupplementNotFoundException("Supplement log not found: " + id);
        }
        logRepository.deleteById(id);
    }

    private static void validateAndApplySupplement(Supplement target, SupplementRequest req) {
        String name = normalizeRequired(req.name(), "Nome integratore", 150);
        String brand = normalizeOptional(req.brand(), "Marca", 120);
        validatePositiveDosage(req.dosageAmount());
        String unit = normalizeRequired(req.dosageUnit(), "Unità", 20);

        String timingRaw = normalizeOptional(req.timing(), "Momento", 40);
        String timing = timingRaw != null ? timingRaw.toUpperCase(Locale.ROOT) : "MORNING";
        if (!VALID_TIMINGS.contains(timing)) {
            throw new IllegalArgumentException("Invalid timing value.");
        }

        int dailyTarget = req.dailyTargetDoses() != null ? req.dailyTargetDoses() : 1;
        if (dailyTarget < 1 || dailyTarget > 20) {
            throw new IllegalArgumentException("Daily target doses must be between 1 and 20.");
        }

        target.setName(name);
        target.setBrand(brand);
        target.setDosageAmount(req.dosageAmount());
        target.setDosageUnit(unit);
        target.setTiming(timing);
        target.setDailyTargetDoses(dailyTarget);
        target.setActive(req.active() != null ? req.active() : Boolean.TRUE);
        target.setNotes(normalizeOptional(req.notes(), "Note", 400));
    }

    private static void validatePositiveDosage(BigDecimal dosage) {
        if (dosage == null || dosage.compareTo(BigDecimal.ZERO) <= 0 || dosage.compareTo(MAX_DOSAGE) > 0) {
            throw new IllegalArgumentException("Dosage amount must be greater than 0 and at most 100000.");
        }
    }

    private static String normalizeRequired(String raw, String field, int maxLen) {
        String val = normalizeOptional(raw, field, maxLen);
        if (val == null) {
            throw new IllegalArgumentException(field + " is required.");
        }
        return val;
    }

    private static String normalizeOptional(String raw, String field, int maxLen) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLen) {
            throw new IllegalArgumentException(field + " cannot exceed " + maxLen + " characters.");
        }
        return trimmed;
    }

    public static class SupplementNotFoundException extends RuntimeException {
        public SupplementNotFoundException(String message) {
            super(message);
        }
    }
}
