package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.model.RunningGoal;
import it.giuseppefrattura.garminservice.model.RunningHrZone;
import it.giuseppefrattura.garminservice.model.RunningShoe;
import it.giuseppefrattura.garminservice.model.Vo2MaxLog;
import it.giuseppefrattura.garminservice.repository.RunningGoalRepository;
import it.giuseppefrattura.garminservice.repository.RunningHrZoneRepository;
import it.giuseppefrattura.garminservice.repository.RunningShoeRepository;
import it.giuseppefrattura.garminservice.repository.Vo2MaxLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Service managing running shoe rotation, consistency goals, and VO2 Max history.
 */
@Service
public class RunningExtrasService {

    private static final Set<String> VALID_PERIODS = Set.of("WEEKLY", "MONTHLY");
    private static final BigDecimal MAX_KM = new BigDecimal("50000");

    private final RunningShoeRepository shoeRepository;
    private final RunningGoalRepository goalRepository;
    private final Vo2MaxLogRepository vo2Repository;
    private final RunningHrZoneRepository hrZoneRepository;

    public RunningExtrasService(
            RunningShoeRepository shoeRepository,
            RunningGoalRepository goalRepository,
            Vo2MaxLogRepository vo2Repository,
            RunningHrZoneRepository hrZoneRepository) {
        this.shoeRepository = shoeRepository;
        this.goalRepository = goalRepository;
        this.vo2Repository = vo2Repository;
        this.hrZoneRepository = hrZoneRepository;
    }

    public record ShoeRequest(
            String name,
            String brand,
            BigDecimal initialKm,
            BigDecimal loggedKm,
            BigDecimal maxKm,
            Boolean active,
            Boolean retired,
            String notes
    ) {}

    public record GoalRequest(
            String title,
            String periodType,
            Integer targetRuns,
            Integer targetMinutes,
            Boolean active
    ) {}

    public record Vo2Request(
            LocalDate measuredDate,
            BigDecimal vo2Max,
            Integer restingHr,
            String source,
            String notes
    ) {}

    @Transactional(readOnly = true)
    public Map<String, Object> getOverview() {
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        LocalDate monthStart = today.withDayOfMonth(1);

        List<RunningHrZone> runs = hrZoneRepository.findAllByOrderByRunDateDescRunTimeDesc();
        int weeklyRuns = 0;
        double weeklyMinutes = 0;
        int monthlyRuns = 0;
        double monthlyMinutes = 0;

        for (RunningHrZone r : runs) {
            LocalDate d = r.getRunDate();
            if (d == null) continue;
            double mins = zoneSum(r);
            if (!d.isBefore(weekStart) && !d.isAfter(today)) {
                weeklyRuns++;
                weeklyMinutes += mins;
            }
            if (!d.isBefore(monthStart) && !d.isAfter(today)) {
                monthlyRuns++;
                monthlyMinutes += mins;
            }
        }

        List<Map<String, Object>> shoes = shoeRepository.findAllByOrderByRetiredAscActiveDescNameAsc()
                .stream()
                .map(s -> {
                    BigDecimal init = zeroIfNull(s.getInitialKm());
                    BigDecimal logged = zeroIfNull(s.getLoggedKm());
                    BigDecimal max = s.getMaxKm() != null && s.getMaxKm().compareTo(BigDecimal.ZERO) > 0
                            ? s.getMaxKm() : new BigDecimal("650.00");
                    BigDecimal total = init.add(logged).setScale(2, RoundingMode.HALF_UP);
                    int wearPct = (int) Math.min(100, Math.round(total.doubleValue() * 100.0 / max.doubleValue()));
                    boolean needsReplacement = total.compareTo(max) >= 0;

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", s.getId());
                    m.put("name", s.getName());
                    m.put("brand", s.getBrand());
                    m.put("initialKm", init);
                    m.put("loggedKm", logged);
                    m.put("totalKm", total);
                    m.put("maxKm", max);
                    m.put("wearPct", wearPct);
                    m.put("needsReplacement", needsReplacement);
                    m.put("active", Boolean.TRUE.equals(s.getActive()));
                    m.put("retired", Boolean.TRUE.equals(s.getRetired()));
                    m.put("notes", s.getNotes());
                    return m;
                }).toList();

        final int wRuns = weeklyRuns;
        final int wMins = (int) Math.round(weeklyMinutes);
        final int mRuns = monthlyRuns;
        final int mMins = (int) Math.round(monthlyMinutes);

        List<Map<String, Object>> goals = goalRepository.findAllByOrderByActiveDescPeriodTypeAscTitleAsc()
                .stream()
                .map(g -> {
                    boolean isWeekly = !"MONTHLY".equalsIgnoreCase(g.getPeriodType());
                    int actualRuns = isWeekly ? wRuns : mRuns;
                    int actualMinutes = isWeekly ? wMins : mMins;
                    int targetRuns = g.getTargetRuns() != null ? g.getTargetRuns() : 0;
                    int targetMinutes = g.getTargetMinutes() != null ? g.getTargetMinutes() : 0;

                    int pct;
                    if (targetMinutes > 0) {
                        pct = (int) Math.min(100, Math.round(actualMinutes * 100.0 / targetMinutes));
                    } else if (targetRuns > 0) {
                        pct = (int) Math.min(100, Math.round(actualRuns * 100.0 / targetRuns));
                    } else {
                        pct = 0;
                    }

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", g.getId());
                    m.put("title", g.getTitle());
                    m.put("periodType", g.getPeriodType());
                    m.put("targetRuns", targetRuns);
                    m.put("targetMinutes", targetMinutes);
                    m.put("actualRuns", actualRuns);
                    m.put("actualMinutes", actualMinutes);
                    m.put("progressPct", pct);
                    m.put("active", Boolean.TRUE.equals(g.getActive()));
                    return m;
                }).toList();

        List<Vo2MaxLog> vo2Logs = vo2Repository.findAllByOrderByMeasuredDateAscIdAsc();
        Map<String, Object> liveSummary = new LinkedHashMap<>();
        liveSummary.put("weeklyRuns", wRuns);
        liveSummary.put("weeklyMinutes", wMins);
        liveSummary.put("monthlyRuns", mRuns);
        liveSummary.put("monthlyMinutes", mMins);
        liveSummary.put("latestVo2Max", vo2Logs.isEmpty() ? null : vo2Logs.get(vo2Logs.size() - 1).getVo2Max());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("shoes", shoes);
        result.put("goals", goals);
        result.put("vo2Logs", vo2Logs);
        result.put("liveSummary", liveSummary);
        return result;
    }

    @Transactional
    public RunningShoe createShoe(ShoeRequest req) {
        if (req == null) throw new IllegalArgumentException("Shoe payload is required.");
        RunningShoe s = new RunningShoe();
        applyShoe(s, req);
        return shoeRepository.save(s);
    }

    @Transactional
    public RunningShoe updateShoe(Long id, ShoeRequest req) {
        if (req == null) throw new IllegalArgumentException("Shoe payload is required.");
        RunningShoe existing = shoeRepository.findById(id)
                .orElseThrow(() -> new RunningResourceNotFoundException("Running shoe not found: " + id));
        applyShoe(existing, req);
        return shoeRepository.save(existing);
    }

    @Transactional
    public RunningShoe addShoeKm(Long id, BigDecimal km) {
        if (km == null || km.compareTo(BigDecimal.ZERO) <= 0 || km.compareTo(new BigDecimal("1000")) > 0) {
            throw new IllegalArgumentException("Distance km must be between 0 and 1000.");
        }
        RunningShoe existing = shoeRepository.findById(id)
                .orElseThrow(() -> new RunningResourceNotFoundException("Running shoe not found: " + id));
        existing.setLoggedKm(zeroIfNull(existing.getLoggedKm()).add(km).setScale(2, RoundingMode.HALF_UP));
        return shoeRepository.save(existing);
    }

    @Transactional
    public void deleteShoe(Long id) {
        if (!shoeRepository.existsById(id)) {
            throw new RunningResourceNotFoundException("Running shoe not found: " + id);
        }
        shoeRepository.deleteById(id);
    }

    @Transactional
    public RunningGoal createGoal(GoalRequest req) {
        if (req == null) throw new IllegalArgumentException("Goal payload is required.");
        RunningGoal g = new RunningGoal();
        applyGoal(g, req);
        return goalRepository.save(g);
    }

    @Transactional
    public RunningGoal updateGoal(Long id, GoalRequest req) {
        if (req == null) throw new IllegalArgumentException("Goal payload is required.");
        RunningGoal existing = goalRepository.findById(id)
                .orElseThrow(() -> new RunningResourceNotFoundException("Running goal not found: " + id));
        applyGoal(existing, req);
        return goalRepository.save(existing);
    }

    @Transactional
    public void deleteGoal(Long id) {
        if (!goalRepository.existsById(id)) {
            throw new RunningResourceNotFoundException("Running goal not found: " + id);
        }
        goalRepository.deleteById(id);
    }

    @Transactional
    public Vo2MaxLog addVo2Log(Vo2Request req) {
        if (req == null) throw new IllegalArgumentException("VO2 Max payload is required.");
        if (req.vo2Max() == null || req.vo2Max().compareTo(new BigDecimal("10")) < 0
                || req.vo2Max().compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("VO2 Max must be between 10 and 100.");
        }
        if (req.restingHr() != null && (req.restingHr() < 25 || req.restingHr() > 140)) {
            throw new IllegalArgumentException("Resting HR must be between 25 and 140 bpm.");
        }
        Vo2MaxLog log = new Vo2MaxLog();
        log.setMeasuredDate(req.measuredDate() != null ? req.measuredDate() : LocalDate.now());
        log.setVo2Max(req.vo2Max().setScale(2, RoundingMode.HALF_UP));
        log.setRestingHr(req.restingHr());
        String src = trimOrNull(req.source(), 40);
        log.setSource(src != null ? src.toUpperCase(Locale.ROOT) : "MANUAL");
        log.setNotes(trimOrNull(req.notes(), 300));
        return vo2Repository.save(log);
    }

    @Transactional
    public void deleteVo2Log(Long id) {
        if (!vo2Repository.existsById(id)) {
            throw new RunningResourceNotFoundException("VO2 Max entry not found: " + id);
        }
        vo2Repository.deleteById(id);
    }

    private static void applyShoe(RunningShoe target, ShoeRequest req) {
        String name = trimOrNull(req.name(), 150);
        if (name == null) throw new IllegalArgumentException("Shoe name is required.");
        BigDecimal initialKm = nonNeg(req.initialKm(), "Initial km", MAX_KM);
        BigDecimal loggedKm = nonNeg(req.loggedKm(), "Logged km", MAX_KM);
        BigDecimal maxKm = req.maxKm() != null ? req.maxKm() : new BigDecimal("650.00");
        if (maxKm.compareTo(new BigDecimal("50")) < 0 || maxKm.compareTo(MAX_KM) > 0) {
            throw new IllegalArgumentException("Max km must be between 50 and 50000.");
        }
        target.setName(name);
        target.setBrand(trimOrNull(req.brand(), 100));
        target.setInitialKm(initialKm);
        target.setLoggedKm(loggedKm);
        target.setMaxKm(maxKm);
        target.setActive(req.active() != null ? req.active() : Boolean.TRUE);
        target.setRetired(req.retired() != null ? req.retired() : Boolean.FALSE);
        target.setNotes(trimOrNull(req.notes(), 400));
    }

    private static void applyGoal(RunningGoal target, GoalRequest req) {
        String title = trimOrNull(req.title(), 150);
        if (title == null) throw new IllegalArgumentException("Goal title is required.");
        String periodRaw = trimOrNull(req.periodType(), 20);
        String period = periodRaw != null ? periodRaw.toUpperCase(Locale.ROOT) : "WEEKLY";
        if (!VALID_PERIODS.contains(period)) {
            throw new IllegalArgumentException("Period type must be WEEKLY or MONTHLY.");
        }
        int targetRuns = req.targetRuns() != null ? req.targetRuns() : 0;
        int targetMinutes = req.targetMinutes() != null ? req.targetMinutes() : 0;
        if (targetRuns < 0 || targetRuns > 200 || targetMinutes < 0 || targetMinutes > 20000) {
            throw new IllegalArgumentException("Invalid goal target values.");
        }
        if (targetRuns == 0 && targetMinutes == 0) {
            throw new IllegalArgumentException("Specify target runs or target minutes.");
        }
        target.setTitle(title);
        target.setPeriodType(period);
        target.setTargetRuns(targetRuns);
        target.setTargetMinutes(targetMinutes);
        target.setActive(req.active() != null ? req.active() : Boolean.TRUE);
    }

    private static double zoneSum(RunningHrZone r) {
        return zeroIfNull(r.getZone1Mins()).doubleValue()
                + zeroIfNull(r.getZone2Mins()).doubleValue()
                + zeroIfNull(r.getZone3Mins()).doubleValue()
                + zeroIfNull(r.getZone4Mins()).doubleValue()
                + zeroIfNull(r.getZone5Mins()).doubleValue();
    }

    private static BigDecimal nonNeg(BigDecimal v, String field, BigDecimal max) {
        if (v == null) return BigDecimal.ZERO;
        if (v.compareTo(BigDecimal.ZERO) < 0 || v.compareTo(max) > 0) {
            throw new IllegalArgumentException(field + " out of range.");
        }
        return v;
    }

    private static BigDecimal zeroIfNull(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static String trimOrNull(String raw, int maxLen) {
        if (raw == null) return null;
        String t = raw.trim();
        if (t.isEmpty()) return null;
        if (t.length() > maxLen) throw new IllegalArgumentException("Text exceeds " + maxLen + " chars.");
        return t;
    }

    public static class RunningResourceNotFoundException extends RuntimeException {
        public RunningResourceNotFoundException(String message) {
            super(message);
        }
    }
}
