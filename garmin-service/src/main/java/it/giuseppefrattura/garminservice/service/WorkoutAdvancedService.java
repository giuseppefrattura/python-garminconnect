package it.giuseppefrattura.garminservice.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.giuseppefrattura.garminservice.model.PlateInventory;
import it.giuseppefrattura.garminservice.model.StrengthWorkout;
import it.giuseppefrattura.garminservice.model.StrengthWorkoutSet;
import it.giuseppefrattura.garminservice.model.WorkoutPreset;
import it.giuseppefrattura.garminservice.repository.PlateInventoryRepository;
import it.giuseppefrattura.garminservice.repository.StrengthWorkoutRepository;
import it.giuseppefrattura.garminservice.repository.WorkoutPresetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Service for manual strength workouts, reusable workout presets, and plate inventory loading calculations.
 */
@Service
public class WorkoutAdvancedService {

    private static final List<PlatePair> DEFAULT_PLATES = List.of(
            new PlatePair(new BigDecimal("25"), 2),
            new PlatePair(new BigDecimal("20"), 2),
            new PlatePair(new BigDecimal("15"), 2),
            new PlatePair(new BigDecimal("10"), 2),
            new PlatePair(new BigDecimal("5"), 2),
            new PlatePair(new BigDecimal("2.5"), 2),
            new PlatePair(new BigDecimal("1.25"), 2)
    );

    private final StrengthWorkoutRepository workoutRepository;
    private final WorkoutPresetRepository presetRepository;
    private final PlateInventoryRepository plateRepository;
    private final ObjectMapper objectMapper;

    public WorkoutAdvancedService(
            StrengthWorkoutRepository workoutRepository,
            WorkoutPresetRepository presetRepository,
            PlateInventoryRepository plateRepository,
            ObjectMapper objectMapper) {
        this.workoutRepository = workoutRepository;
        this.presetRepository = presetRepository;
        this.plateRepository = plateRepository;
        this.objectMapper = objectMapper;
    }

    public record ManualSetDto(
            String exerciseName,
            String muscleGroup,
            Integer reps,
            BigDecimal weightKg
    ) {}

    public record ManualWorkoutRequest(
            String activityName,
            LocalDate workoutDate,
            LocalTime workoutTime,
            Integer durationMinutes,
            Integer calories,
            List<ManualSetDto> sets
    ) {}

    public record WorkoutPresetRequest(
            String name,
            String description,
            Integer restSeconds,
            List<ManualSetDto> exercises
    ) {}

    public record PlatePair(
            BigDecimal weightKg,
            Integer pairsCount
    ) {}

    public record PlateInventoryRequest(
            BigDecimal barbellWeightKg,
            List<PlatePair> plates
    ) {}

    @Transactional
    public StrengthWorkout logManualWorkout(ManualWorkoutRequest req) {
        if (req == null || req.sets() == null || req.sets().isEmpty()) {
            throw new IllegalArgumentException("At least one set is required.");
        }
        String name = trimOrNull(req.activityName(), 255);
        if (name == null) {
            name = "Allenamento Forza Manuale";
        }

        StrengthWorkout workout = new StrengthWorkout();
        workout.setActivityId(-Math.abs(System.nanoTime()));
        workout.setActivityName(name);
        workout.setWorkoutDate(req.workoutDate() != null ? req.workoutDate() : LocalDate.now());
        workout.setWorkoutTime(req.workoutTime() != null ? req.workoutTime() : LocalTime.now().withSecond(0).withNano(0));
        workout.setDurationSeconds(req.durationMinutes() != null && req.durationMinutes() > 0
                ? req.durationMinutes() * 60 : 3600);
        workout.setCalories(req.calories() != null && req.calories() >= 0 ? req.calories() : 0);

        int idx = 1;
        for (ManualSetDto s : req.sets()) {
            String exName = s != null ? trimOrNull(s.exerciseName(), 255) : null;
            if (exName == null) {
                throw new IllegalArgumentException("Exercise name is required for every set.");
            }
            Integer reps = s.reps() != null ? s.reps() : 0;
            BigDecimal weight = s.weightKg() != null ? s.weightKg() : BigDecimal.ZERO;
            if (reps < 0 || reps > 500 || weight.compareTo(BigDecimal.ZERO) < 0 || weight.compareTo(new BigDecimal("999")) > 0) {
                throw new IllegalArgumentException("Invalid reps or weight in set #" + idx);
            }
            String muscle = trimOrNull(s.muscleGroup(), 100);
            StrengthWorkoutSet entity = new StrengthWorkoutSet(
                    workout, idx++, exName, exName, muscle != null ? muscle : "Other", reps, weight.setScale(2, RoundingMode.HALF_UP)
            );
            workout.addSet(entity);
        }

        return workoutRepository.save(workout);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllPresets() {
        return presetRepository.findAllByOrderByNameAsc().stream()
                .map(this::toPresetMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> createPreset(WorkoutPresetRequest req) {
        if (req == null) throw new IllegalArgumentException("Preset payload is required.");
        WorkoutPreset preset = new WorkoutPreset();
        applyPreset(preset, req);
        return toPresetMap(presetRepository.save(preset));
    }

    @Transactional
    public Map<String, Object> updatePreset(Long id, WorkoutPresetRequest req) {
        if (req == null) throw new IllegalArgumentException("Preset payload is required.");
        WorkoutPreset existing = presetRepository.findById(id)
                .orElseThrow(() -> new WorkoutResourceNotFoundException("Workout preset not found: " + id));
        applyPreset(existing, req);
        return toPresetMap(presetRepository.save(existing));
    }

    @Transactional
    public void deletePreset(Long id) {
        if (!presetRepository.existsById(id)) {
            throw new WorkoutResourceNotFoundException("Workout preset not found: " + id);
        }
        presetRepository.deleteById(id);
    }

    @Transactional
    public StrengthWorkout logPresetAsWorkout(Long presetId, LocalDate workoutDate) {
        WorkoutPreset preset = presetRepository.findById(presetId)
                .orElseThrow(() -> new WorkoutResourceNotFoundException("Workout preset not found: " + presetId));
        List<ManualSetDto> exercises = parseExercisesJson(preset.getExercisesJson());
        return logManualWorkout(new ManualWorkoutRequest(
                preset.getName(),
                workoutDate != null ? workoutDate : LocalDate.now(),
                LocalTime.now().withSecond(0).withNano(0),
                45,
                0,
                exercises
        ));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPlateInventory() {
        PlateInventory inv = plateRepository.findTopByOrderByIdAsc().orElse(null);
        BigDecimal barbellKg = inv != null && inv.getBarbellWeightKg() != null
                ? inv.getBarbellWeightKg() : new BigDecimal("20.00");
        List<PlatePair> plates = inv != null ? parsePlatesJson(inv.getPlatesJson()) : DEFAULT_PLATES;
        if (plates.isEmpty()) plates = DEFAULT_PLATES;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("barbellWeightKg", barbellKg);
        result.put("plates", plates);
        result.put("isDefault", inv == null);
        return result;
    }

    @Transactional
    public Map<String, Object> savePlateInventory(PlateInventoryRequest req) {
        if (req == null || req.barbellWeightKg() == null || req.plates() == null || req.plates().isEmpty()) {
            throw new IllegalArgumentException("Barbell weight and plates list are required.");
        }
        if (req.barbellWeightKg().compareTo(BigDecimal.ZERO) <= 0 || req.barbellWeightKg().compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Barbell weight must be between 0 and 100 kg.");
        }
        List<PlatePair> cleaned = new ArrayList<>();
        for (PlatePair p : req.plates()) {
            if (p == null || p.weightKg() == null || p.pairsCount() == null) continue;
            if (p.weightKg().compareTo(BigDecimal.ZERO) <= 0 || p.pairsCount() < 0 || p.pairsCount() > 50) {
                throw new IllegalArgumentException("Invalid plate weight or pair count.");
            }
            if (p.pairsCount() > 0) {
                cleaned.add(new PlatePair(p.weightKg(), p.pairsCount()));
            }
        }
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("At least one positive plate pair is required.");
        }
        cleaned.sort(Comparator.comparing(PlatePair::weightKg).reversed());

        PlateInventory inv = plateRepository.findTopByOrderByIdAsc().orElseGet(PlateInventory::new);
        inv.setBarbellWeightKg(req.barbellWeightKg().setScale(2, RoundingMode.HALF_UP));
        try {
            inv.setPlatesJson(objectMapper.writeValueAsString(cleaned));
        } catch (Exception ex) {
            throw new IllegalArgumentException("Could not serialize plate inventory.");
        }
        plateRepository.save(inv);
        return getPlateInventory();
    }

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public Map<String, Object> calculatePlates(BigDecimal targetKg) {
        if (targetKg == null || targetKg.compareTo(BigDecimal.ZERO) <= 0 || targetKg.compareTo(new BigDecimal("1000")) > 0) {
            throw new IllegalArgumentException("Target weight must be between 0 and 1000 kg.");
        }
        Map<String, Object> inv = getPlateInventory();
        BigDecimal barbellKg = (BigDecimal) inv.get("barbellWeightKg");
        List<PlatePair> available = ((List<PlatePair>) inv.get("plates")).stream()
                .sorted(Comparator.comparing(PlatePair::weightKg).reversed())
                .toList();

        double neededPerSide = Math.max(0.0, (targetKg.doubleValue() - barbellKg.doubleValue()) / 2.0);
        double loadedPerSide = 0.0;
        List<Map<String, Object>> perSidePlates = new ArrayList<>();

        for (PlatePair pair : available) {
            double pw = pair.weightKg().doubleValue();
            int availPairs = pair.pairsCount() != null ? pair.pairsCount() : 0;
            int used = 0;
            while (used < availPairs && loadedPerSide + pw <= neededPerSide + 0.001) {
                loadedPerSide += pw;
                used++;
            }
            if (used > 0) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("weightKg", pair.weightKg());
                item.put("countPerSide", used);
                perSidePlates.add(item);
            }
        }

        double achieved = Math.round((barbellKg.doubleValue() + loadedPerSide * 2.0) * 100.0) / 100.0;
        double diff = Math.round((targetKg.doubleValue() - achieved) * 100.0) / 100.0;

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("barbellWeightKg", barbellKg);
        res.put("targetKg", targetKg);
        res.put("achievedKg", achieved);
        res.put("differenceKg", diff);
        res.put("exact", Math.abs(diff) < 0.01);
        res.put("perSidePlates", perSidePlates);
        return res;
    }

    private void applyPreset(WorkoutPreset target, WorkoutPresetRequest req) {
        String name = trimOrNull(req.name(), 150);
        if (name == null) throw new IllegalArgumentException("Preset name is required.");
        if (req.exercises() == null || req.exercises().isEmpty()) {
            throw new IllegalArgumentException("Preset must contain at least one exercise.");
        }
        int rest = req.restSeconds() != null ? req.restSeconds() : 90;
        if (rest < 0 || rest > 600) throw new IllegalArgumentException("Rest seconds must be between 0 and 600.");

        target.setName(name);
        target.setDescription(trimOrNull(req.description(), 400));
        target.setRestSeconds(rest);
        try {
            target.setExercisesJson(objectMapper.writeValueAsString(req.exercises()));
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid preset exercises.");
        }
    }

    private Map<String, Object> toPresetMap(WorkoutPreset p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("name", p.getName());
        m.put("description", p.getDescription());
        m.put("restSeconds", p.getRestSeconds());
        m.put("exercises", parseExercisesJson(p.getExercisesJson()));
        return m;
    }

    private List<ManualSetDto> parseExercisesJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<PlatePair> parsePlatesJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return DEFAULT_PLATES;
        }
    }

    private static String trimOrNull(String raw, int maxLen) {
        if (raw == null) return null;
        String t = raw.trim();
        if (t.isEmpty()) return null;
        return t.length() <= maxLen ? t : t.substring(0, maxLen);
    }

    public static class WorkoutResourceNotFoundException extends RuntimeException {
        public WorkoutResourceNotFoundException(String message) {
            super(message);
        }
    }
}
