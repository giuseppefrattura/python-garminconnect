package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.model.CyclingWorkout;
import it.giuseppefrattura.garminservice.service.CyclingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CyclingControllerTest {

    @Mock
    private CyclingService cyclingService;

    private CyclingController controller;

    @BeforeEach
    void setUp() {
        controller = new CyclingController(cyclingService, 30);
    }

    @Test
    void overviewDelegatesToService() {
        Map<String, Object> expected = Map.of("status", "success", "ftpWatts", 240);
        when(cyclingService.getCyclingOverview()).thenReturn(expected);

        ResponseEntity<Map<String, Object>> response = controller.overview();

        assertEquals(200, response.getStatusCode().value());
        assertEquals(expected, response.getBody());
    }

    @Test
    void workoutsFromDbDelegatesToService() {
        CyclingWorkout workout = new CyclingWorkout();
        workout.setActivityName("Morning Ride");
        when(cyclingService.getWorkoutsFromDb()).thenReturn(List.of(workout));

        ResponseEntity<List<CyclingWorkout>> response = controller.workoutsFromDb();

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals("Morning Ride", response.getBody().get(0).getActivityName());
    }

    @Test
    void syncUsesDefaultDaysWhenOmitted() {
        Map<String, Object> expected = Map.of("status", "success");
        when(cyclingService.syncCyclingWorkouts(30, null)).thenReturn(expected);

        ResponseEntity<Map<String, Object>> response = controller.sync(null, null);

        assertEquals(200, response.getStatusCode().value());
        verify(cyclingService).syncCyclingWorkouts(30, null);
    }

    @Test
    void updateFtpRejectsOutOfRangeAndAcceptsValidWatts() {
        ResponseEntity<Map<String, Object>> bad = controller.updateFtp(20);
        assertEquals(400, bad.getStatusCode().value());
        verify(cyclingService, never()).updateFtp(anyInt());

        when(cyclingService.updateFtp(260)).thenReturn(Map.of("status", "success", "ftpWatts", 260));
        ResponseEntity<Map<String, Object>> ok = controller.updateFtp(260);
        assertEquals(200, ok.getStatusCode().value());
        verify(cyclingService).updateFtp(260);
    }
}
