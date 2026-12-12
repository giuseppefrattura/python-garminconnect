package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.model.RunningGoal;
import it.giuseppefrattura.garminservice.model.RunningHrZone;
import it.giuseppefrattura.garminservice.model.RunningShoe;
import it.giuseppefrattura.garminservice.model.Vo2MaxLog;
import it.giuseppefrattura.garminservice.repository.RunningGoalRepository;
import it.giuseppefrattura.garminservice.repository.RunningHrZoneRepository;
import it.giuseppefrattura.garminservice.repository.RunningShoeRepository;
import it.giuseppefrattura.garminservice.repository.Vo2MaxLogRepository;
import it.giuseppefrattura.garminservice.service.RunningExtrasService.GoalRequest;
import it.giuseppefrattura.garminservice.service.RunningExtrasService.ShoeRequest;
import it.giuseppefrattura.garminservice.service.RunningExtrasService.Vo2Request;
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

class RunningExtrasServiceTest {

    private RunningShoeRepository shoeRepository;
    private RunningGoalRepository goalRepository;
    private Vo2MaxLogRepository vo2Repository;
    private RunningHrZoneRepository hrZoneRepository;
    private RunningExtrasService service;

    @BeforeEach
    void setUp() {
        shoeRepository = mock(RunningShoeRepository.class);
        goalRepository = mock(RunningGoalRepository.class);
        vo2Repository = mock(Vo2MaxLogRepository.class);
        hrZoneRepository = mock(RunningHrZoneRepository.class);
        service = new RunningExtrasService(shoeRepository, goalRepository, vo2Repository, hrZoneRepository);
    }

    @Test
    @SuppressWarnings("unchecked")
    void overviewCalculatesShoeWearGoalProgressAndVo2() {
        RunningShoe shoe = new RunningShoe();
        shoe.setId(1L);
        shoe.setName("Pegasus 41");
        shoe.setInitialKm(new BigDecimal("100"));
        shoe.setLoggedKm(new BigDecimal("600"));
        shoe.setMaxKm(new BigDecimal("650"));

        RunningGoal goal = new RunningGoal();
        goal.setId(2L);
        goal.setTitle("2 uscite settimanali");
        goal.setPeriodType("WEEKLY");
        goal.setTargetRuns(2);
        goal.setTargetMinutes(60);

        RunningHrZone runToday = new RunningHrZone();
        runToday.setRunDate(LocalDate.now());
        runToday.setZone2Mins(new BigDecimal("45"));

        Vo2MaxLog vo2 = new Vo2MaxLog();
        vo2.setMeasuredDate(LocalDate.now());
        vo2.setVo2Max(new BigDecimal("52.50"));

        doReturn(List.of(shoe)).when(shoeRepository).findAllByOrderByRetiredAscActiveDescNameAsc();
        doReturn(List.of(goal)).when(goalRepository).findAllByOrderByActiveDescPeriodTypeAscTitleAsc();
        doReturn(List.of(runToday)).when(hrZoneRepository).findAllByOrderByRunDateDescRunTimeDesc();
        doReturn(List.of(vo2)).when(vo2Repository).findAllByOrderByMeasuredDateAscIdAsc();

        Map<String, Object> overview = service.getOverview();
        List<Map<String, Object>> shoes = (List<Map<String, Object>>) overview.get("shoes");
        assertEquals(true, shoes.get(0).get("needsReplacement"));
        assertEquals(100, shoes.get(0).get("wearPct"));

        List<Map<String, Object>> goals = (List<Map<String, Object>>) overview.get("goals");
        assertEquals(1, goals.get(0).get("actualRuns"));
        assertEquals(75, goals.get(0).get("progressPct"));

        Map<String, Object> live = (Map<String, Object>) overview.get("liveSummary");
        assertEquals(new BigDecimal("52.50"), live.get("latestVo2Max"));
    }

    @Test
    void crudOperationsAndValidationWork() {
        RunningShoe shoe = new RunningShoe();
        shoe.setId(1L);
        shoe.setLoggedKm(new BigDecimal("50"));
        doReturn(Optional.of(shoe)).when(shoeRepository).findById(1L);
        when(shoeRepository.save(any(RunningShoe.class))).thenAnswer(inv -> inv.getArgument(0));

        RunningShoe updated = service.addShoeKm(1L, new BigDecimal("12.5"));
        assertEquals(new BigDecimal("62.50"), updated.getLoggedKm());

        assertThrows(IllegalArgumentException.class, () -> service.createShoe(
                new ShoeRequest("", null, null, null, null, true, false, null)));
        assertThrows(IllegalArgumentException.class, () -> service.createGoal(
                new GoalRequest("Test", "WEEKLY", 0, 0, true)));
        assertThrows(IllegalArgumentException.class, () -> service.addVo2Log(
                new Vo2Request(LocalDate.now(), new BigDecimal("5"), null, null, null)));
    }
}
