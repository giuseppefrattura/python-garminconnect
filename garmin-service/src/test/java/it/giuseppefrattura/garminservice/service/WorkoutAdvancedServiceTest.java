package it.giuseppefrattura.garminservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.giuseppefrattura.garminservice.model.PlateInventory;
import it.giuseppefrattura.garminservice.model.StrengthWorkout;
import it.giuseppefrattura.garminservice.repository.PlateInventoryRepository;
import it.giuseppefrattura.garminservice.repository.StrengthWorkoutRepository;
import it.giuseppefrattura.garminservice.repository.WorkoutPresetRepository;
import it.giuseppefrattura.garminservice.service.WorkoutAdvancedService.ManualSetDto;
import it.giuseppefrattura.garminservice.service.WorkoutAdvancedService.ManualWorkoutRequest;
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

class WorkoutAdvancedServiceTest {

    private StrengthWorkoutRepository workoutRepository;
    private WorkoutPresetRepository presetRepository;
    private PlateInventoryRepository plateRepository;
    private WorkoutAdvancedService service;

    @BeforeEach
    void setUp() {
        workoutRepository = mock(StrengthWorkoutRepository.class);
        presetRepository = mock(WorkoutPresetRepository.class);
        plateRepository = mock(PlateInventoryRepository.class);
        service = new WorkoutAdvancedService(workoutRepository, presetRepository, plateRepository, new ObjectMapper());
    }

    @Test
    void manualWorkoutSavesSyntheticNegativeActivityId() {
        when(workoutRepository.save(any(StrengthWorkout.class))).thenAnswer(inv -> inv.getArgument(0));
        StrengthWorkout saved = service.logManualWorkout(new ManualWorkoutRequest(
                "Push Day",
                LocalDate.of(2026, 12, 11),
                null,
                50,
                320,
                List.of(new ManualSetDto("Panca Piana", "Chest", 8, new BigDecimal("80")))
        ));
        assertTrue(saved.getActivityId() < 0);
        assertEquals(1, saved.getSets().size());
        assertEquals("Panca Piana", saved.getSets().get(0).getExerciseName());
    }

    @Test
    @SuppressWarnings("unchecked")
    void calculatePlatesRespectsOwnedInventoryLimits() {
        PlateInventory inv = new PlateInventory();
        inv.setBarbellWeightKg(new BigDecimal("20"));
        inv.setPlatesJson("[{\"weightKg\":20,\"pairsCount\":1},{\"weightKg\":10,\"pairsCount\":1}]");
        doReturn(Optional.of(inv)).when(plateRepository).findTopByOrderByIdAsc();

        Map<String, Object> exact80 = service.calculatePlates(new BigDecimal("80"));
        assertEquals(80.0, exact80.get("achievedKg"));
        assertEquals(true, exact80.get("exact"));
        assertEquals(2, ((List<?>) exact80.get("perSidePlates")).size());

        Map<String, Object> capped100 = service.calculatePlates(new BigDecimal("100"));
        assertEquals(80.0, capped100.get("achievedKg")); // limited by 1 pair of 20 + 1 pair of 10
        assertEquals(false, capped100.get("exact"));
    }
}
