package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.client.OpenMeteoClient;
import it.giuseppefrattura.garminservice.model.CyclingWorkout;
import it.giuseppefrattura.garminservice.model.FitnessChallenge;
import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import it.giuseppefrattura.garminservice.model.GymMachine;
import it.giuseppefrattura.garminservice.model.StrengthWorkout;
import it.giuseppefrattura.garminservice.repository.CyclingWorkoutRepository;
import it.giuseppefrattura.garminservice.repository.FitnessChallengeRepository;
import it.giuseppefrattura.garminservice.repository.FoodLogEntryRepository;
import it.giuseppefrattura.garminservice.repository.GymMachineRepository;
import it.giuseppefrattura.garminservice.repository.StrengthWorkoutRepository;
import it.giuseppefrattura.garminservice.repository.StrengthWorkoutSetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Service for searchable exercise library, gym machines settings, fitness challenges, and Open-Meteo weather.
 */
@Service
public class TrainingCatalogService {

    private static final Set<String> VALID_METRIC_TYPES = Set.of(
            "CYCLING_KM", "WORKOUT_COUNT", "NUTRITION_DAYS", "MANUAL"
    );

    private static final List<ExerciseEntry> BUILTIN_EXERCISES = List.of(
            new ExerciseEntry("Panca Piana Bilanciere", "Chest", "Barbell", "Compound spinta orizzontale", "BUILTIN"),
            new ExerciseEntry("Panca Inclinata Manubri", "Chest", "Dumbbell", "Focus fasci clavicolari pettorali", "BUILTIN"),
            new ExerciseEntry("Croci ai Cavi / Chest Fly", "Chest", "Cable", "Isolamento pettorali", "BUILTIN"),
            new ExerciseEntry("Dips alle Parallele", "Chest", "Bodyweight", "Petto basso e tricipiti", "BUILTIN"),
            new ExerciseEntry("Chest Press Macchina", "Chest", "Machine", "Spinta guidata pettorali", "BUILTIN"),
            new ExerciseEntry("Lat Machine Presa Larga", "Back", "Machine", "Gran dorsale verticale", "BUILTIN"),
            new ExerciseEntry("Trazioni alla Sbarra (Pull-up)", "Back", "Bodyweight", "Dorso e bicipiti", "BUILTIN"),
            new ExerciseEntry("Rematore con Bilanciere", "Back", "Barbell", "Spessore dorso", "BUILTIN"),
            new ExerciseEntry("Pulley Basso / Seated Row", "Back", "Cable", "Trapezio medio e romboidi", "BUILTIN"),
            new ExerciseEntry("Face Pull ai Cavi", "Back", "Cable", "Deltoidi posteriori e cuffia", "BUILTIN"),
            new ExerciseEntry("Squat con Bilanciere", "Legs", "Barbell", "Quadricipiti e glutei", "BUILTIN"),
            new ExerciseEntry("Leg Press 45°", "Legs", "Machine", "Spinta arti inferiori", "BUILTIN"),
            new ExerciseEntry("Stacco Rumeno (RDL)", "Legs", "Barbell", "Femorali e glutei", "BUILTIN"),
            new ExerciseEntry("Leg Extension", "Legs", "Machine", "Isolamento quadricipiti", "BUILTIN"),
            new ExerciseEntry("Leg Curl Sdraiato / Seduto", "Legs", "Machine", "Isolamento femorali", "BUILTIN"),
            new ExerciseEntry("Affondi Camminati / Bulgarian Split Squat", "Legs", "Dumbbell", "Unilaterale gambe e glutei", "BUILTIN"),
            new ExerciseEntry("Calf Raise in Piedi", "Legs", "Machine", "Polpacci (gastrocnemio)", "BUILTIN"),
            new ExerciseEntry("Military Press / Overhead Press", "Shoulders", "Barbell", "Spinta verticale spalle", "BUILTIN"),
            new ExerciseEntry("Alzate Laterali Manubri", "Shoulders", "Dumbbell", "Deltoide laterale", "BUILTIN"),
            new ExerciseEntry("Shoulder Press Macchina", "Shoulders", "Machine", "Spinta guidata deltoidi", "BUILTIN"),
            new ExerciseEntry("Alzate Posteriori su Panca", "Shoulders", "Dumbbell", "Deltoide posteriore", "BUILTIN"),
            new ExerciseEntry("Curl con Bilanciere EZ", "Biceps", "Barbell", "Bicipiti brachiali", "BUILTIN"),
            new ExerciseEntry("Curl Alternato Manubri", "Biceps", "Dumbbell", "Supinazione bicipiti", "BUILTIN"),
            new ExerciseEntry("Hammer Curl", "Biceps", "Dumbbell", "Brachiale e brachioradiale", "BUILTIN"),
            new ExerciseEntry("French Press / Skull Crusher", "Triceps", "Barbell", "Capo lungo tricipiti", "BUILTIN"),
            new ExerciseEntry("Pushdown ai Cavi con Corda", "Triceps", "Cable", "Estensione tricipiti", "BUILTIN"),
            new ExerciseEntry("Plank Addominale", "Core", "Bodyweight", "Isometria core", "BUILTIN"),
            new ExerciseEntry("Crunch ai Cavi / Hanging Leg Raise", "Core", "Cable", "Retto addominale", "BUILTIN"),
            new ExerciseEntry("Ab Wheel Rollout", "Core", "Bodyweight", "Controllo anti-estensione core", "BUILTIN")
    );

    private final GymMachineRepository machineRepository;
    private final FitnessChallengeRepository challengeRepository;
    private final StrengthWorkoutRepository strengthRepository;
    private final StrengthWorkoutSetRepository setRepository;
    private final CyclingWorkoutRepository cyclingRepository;
    private final FoodLogEntryRepository foodRepository;
    private final OpenMeteoClient openMeteoClient;

    public TrainingCatalogService(
            GymMachineRepository machineRepository,
            FitnessChallengeRepository challengeRepository,
            StrengthWorkoutRepository strengthRepository,
            StrengthWorkoutSetRepository setRepository,
            CyclingWorkoutRepository cyclingRepository,
            FoodLogEntryRepository foodRepository,
            OpenMeteoClient openMeteoClient) {
        this.machineRepository = machineRepository;
        this.challengeRepository = challengeRepository;
        this.strengthRepository = strengthRepository;
        this.setRepository = setRepository;
        this.cyclingRepository = cyclingRepository;
        this.foodRepository = foodRepository;
        this.openMeteoClient = openMeteoClient;
    }

    public record ExerciseEntry(
            String name,
            String muscleGroup,
            String equipment,
            String description,
            String source
    ) {}

    public record MachineRequest(
            String name,
            String muscleGroup,
            String seatSetting,
            String pinSetting,
            BigDecimal defaultWeightKg,
            String notes
    ) {}

    public record ChallengeRequest(
            String title,
            String metricType,
            BigDecimal targetValue,
            BigDecimal manualProgress,
            LocalDate startDate,
            LocalDate endDate,
            String notes
    ) {}

    @Transactional(readOnly = true)
    public List<ExerciseEntry> searchExerciseLibrary(String muscleGroup, String query) {
        String mgFilter = muscleGroup != null && !muscleGroup.isBlank() && !"ALL".equalsIgnoreCase(muscleGroup)
                ? muscleGroup.trim().toLowerCase(Locale.ROOT) : null;
        String qFilter = query != null && !query.isBlank() ? query.trim().toLowerCase(Locale.ROOT) : null;

        List<ExerciseEntry> merged = new ArrayList<>(BUILTIN_EXERCISES);
        Set<String> seenNames = new LinkedHashSet<>();
        BUILTIN_EXERCISES.forEach(e -> seenNames.add(e.name().toLowerCase(Locale.ROOT)));

        for (String dbName : setRepository.findDistinctExerciseNames()) {
            if (dbName != null && !dbName.isBlank() && seenNames.add(dbName.toLowerCase(Locale.ROOT))) {
                merged.add(new ExerciseEntry(dbName, "Custom/Garmin", "Storico", "Esercizio dai tuoi allenamenti", "DB"));
            }
        }

        return merged.stream()
                .filter(e -> mgFilter == null || e.muscleGroup().toLowerCase(Locale.ROOT).contains(mgFilter))
                .filter(e -> qFilter == null
                        || e.name().toLowerCase(Locale.ROOT).contains(qFilter)
                        || e.muscleGroup().toLowerCase(Locale.ROOT).contains(qFilter)
                        || e.equipment().toLowerCase(Locale.ROOT).contains(qFilter))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GymMachine> getMachines() {
        return machineRepository.findAllByOrderByMuscleGroupAscNameAsc();
    }

    @Transactional
    public GymMachine createMachine(MachineRequest req) {
        if (req == null) throw new IllegalArgumentException("Machine payload is required.");
        GymMachine m = new GymMachine();
        applyMachine(m, req);
        return machineRepository.save(m);
    }

    @Transactional
    public GymMachine updateMachine(Long id, MachineRequest req) {
        if (req == null) throw new IllegalArgumentException("Machine payload is required.");
        GymMachine existing = machineRepository.findById(id)
                .orElseThrow(() -> new CatalogResourceNotFoundException("Gym machine not found: " + id));
        applyMachine(existing, req);
        return machineRepository.save(existing);
    }

    @Transactional
    public void deleteMachine(Long id) {
        if (!machineRepository.existsById(id)) {
            throw new CatalogResourceNotFoundException("Gym machine not found: " + id);
        }
        machineRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getChallenges() {
        List<FitnessChallenge> list = challengeRepository.findAllByOrderByEndDateDescIdDesc();
        List<CyclingWorkout> rides = list.isEmpty() ? List.of() : cyclingRepository.findAllByOrderByWorkoutDateDescWorkoutTimeDesc();
        List<StrengthWorkout> workouts = list.isEmpty() ? List.of() : strengthRepository.findAllByOrderByWorkoutDateDescWorkoutTimeDesc();

        return list.stream().map(c -> {
            double autoProgress = computeAutoProgress(c, rides, workouts);
            double manual = c.getManualProgress() != null ? c.getManualProgress().doubleValue() : 0.0;
            double effective = "MANUAL".equals(c.getMetricType()) ? manual : (autoProgress + manual);
            double target = c.getTargetValue() != null && c.getTargetValue().doubleValue() > 0
                    ? c.getTargetValue().doubleValue() : 1.0;
            int pct = (int) Math.min(100, Math.round(effective * 100.0 / target));

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("title", c.getTitle());
            m.put("metricType", c.getMetricType());
            m.put("targetValue", c.getTargetValue());
            m.put("manualProgress", c.getManualProgress());
            m.put("effectiveValue", Math.round(effective * 10.0) / 10.0);
            m.put("progressPct", pct);
            m.put("completed", effective >= target);
            m.put("startDate", c.getStartDate());
            m.put("endDate", c.getEndDate());
            m.put("notes", c.getNotes());
            return m;
        }).toList();
    }

    @Transactional
    public FitnessChallenge createChallenge(ChallengeRequest req) {
        if (req == null) throw new IllegalArgumentException("Challenge payload is required.");
        FitnessChallenge c = new FitnessChallenge();
        applyChallenge(c, req);
        return challengeRepository.save(c);
    }

    @Transactional
    public FitnessChallenge updateChallenge(Long id, ChallengeRequest req) {
        if (req == null) throw new IllegalArgumentException("Challenge payload is required.");
        FitnessChallenge existing = challengeRepository.findById(id)
                .orElseThrow(() -> new CatalogResourceNotFoundException("Challenge not found: " + id));
        applyChallenge(existing, req);
        return challengeRepository.save(existing);
    }

    @Transactional
    public FitnessChallenge addChallengeProgress(Long id, BigDecimal delta) {
        if (delta == null || delta.compareTo(BigDecimal.ZERO) <= 0 || delta.compareTo(new BigDecimal("100000")) > 0) {
            throw new IllegalArgumentException("Progress delta must be positive.");
        }
        FitnessChallenge c = challengeRepository.findById(id)
                .orElseThrow(() -> new CatalogResourceNotFoundException("Challenge not found: " + id));
        BigDecimal cur = c.getManualProgress() != null ? c.getManualProgress() : BigDecimal.ZERO;
        c.setManualProgress(cur.add(delta));
        return challengeRepository.save(c);
    }

    @Transactional
    public void deleteChallenge(Long id) {
        if (!challengeRepository.existsById(id)) {
            throw new CatalogResourceNotFoundException("Challenge not found: " + id);
        }
        challengeRepository.deleteById(id);
    }

    public Map<String, Object> getWeather(double lat, double lon, LocalDate date) {
        if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
            throw new IllegalArgumentException("Invalid latitude or longitude.");
        }
        return openMeteoClient.getDailyWeather(lat, lon, date);
    }

    private double computeAutoProgress(
            FitnessChallenge c,
            List<CyclingWorkout> rides,
            List<StrengthWorkout> workouts) {
        LocalDate start = c.getStartDate();
        LocalDate end = c.getEndDate();
        return switch (c.getMetricType()) {
            case "CYCLING_KM" -> rides.stream()
                    .filter(r -> r.getWorkoutDate() != null && !r.getWorkoutDate().isBefore(start) && !r.getWorkoutDate().isAfter(end))
                    .mapToDouble(r -> r.getDistanceKm() != null ? r.getDistanceKm().doubleValue() : 0.0)
                    .sum();
            case "WORKOUT_COUNT" -> workouts.stream()
                    .filter(w -> w.getWorkoutDate() != null && !w.getWorkoutDate().isBefore(start) && !w.getWorkoutDate().isAfter(end))
                    .count();
            case "NUTRITION_DAYS" -> foodRepository.findByEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(start, end)
                    .stream()
                    .map(FoodLogEntry::getEntryDate)
                    .distinct()
                    .count();
            default -> 0.0;
        };
    }

    private static void applyMachine(GymMachine target, MachineRequest req) {
        String name = trimOrNull(req.name(), 150);
        String mg = trimOrNull(req.muscleGroup(), 80);
        if (name == null || mg == null) {
            throw new IllegalArgumentException("Machine name and muscle group are required.");
        }
        if (req.defaultWeightKg() != null && (req.defaultWeightKg().compareTo(BigDecimal.ZERO) < 0
                || req.defaultWeightKg().compareTo(new BigDecimal("1000")) > 0)) {
            throw new IllegalArgumentException("Default weight must be between 0 and 1000 kg.");
        }
        target.setName(name);
        target.setMuscleGroup(mg);
        target.setSeatSetting(trimOrNull(req.seatSetting(), 60));
        target.setPinSetting(trimOrNull(req.pinSetting(), 60));
        target.setDefaultWeightKg(req.defaultWeightKg());
        target.setNotes(trimOrNull(req.notes(), 400));
    }

    private static void applyChallenge(FitnessChallenge target, ChallengeRequest req) {
        String title = trimOrNull(req.title(), 150);
        if (title == null) throw new IllegalArgumentException("Challenge title is required.");
        String metricRaw = trimOrNull(req.metricType(), 30);
        String metric = metricRaw != null ? metricRaw.toUpperCase(Locale.ROOT) : "MANUAL";
        if (!VALID_METRIC_TYPES.contains(metric)) {
            throw new IllegalArgumentException("Invalid challenge metric type.");
        }
        if (req.targetValue() == null || req.targetValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Target value must be positive.");
        }
        LocalDate start = req.startDate() != null ? req.startDate() : LocalDate.now().withDayOfMonth(1);
        LocalDate end = req.endDate() != null ? req.endDate() : start.plusDays(30);
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("End date cannot precede start date.");
        }
        target.setTitle(title);
        target.setMetricType(metric);
        target.setTargetValue(req.targetValue());
        target.setManualProgress(req.manualProgress() != null ? req.manualProgress() : BigDecimal.ZERO);
        target.setStartDate(start);
        target.setEndDate(end);
        target.setNotes(trimOrNull(req.notes(), 400));
    }

    private static String trimOrNull(String raw, int maxLen) {
        if (raw == null) return null;
        String t = raw.trim();
        if (t.isEmpty()) return null;
        if (t.length() > maxLen) throw new IllegalArgumentException("Text exceeds " + maxLen + " chars.");
        return t;
    }

    public static class CatalogResourceNotFoundException extends RuntimeException {
        public CatalogResourceNotFoundException(String message) {
            super(message);
        }
    }
}
