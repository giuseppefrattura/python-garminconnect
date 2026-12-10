package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.model.CyclingWorkout;
import it.giuseppefrattura.garminservice.service.CyclingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * REST controller for Garmin + Strava cycling workouts, metrics, and FTP settings.
 */
@RestController
@RequestMapping("/api/cycling")
public class CyclingController {

    private final CyclingService cyclingService;
    private final int defaultDays;

    public CyclingController(
            CyclingService cyclingService,
            @Value("${garmin.cycling.default-days:30}") int defaultDays) {
        this.cyclingService = cyclingService;
        this.defaultDays = defaultDays;
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> overview() {
        return ResponseEntity.ok(cyclingService.getCyclingOverview());
    }

    @GetMapping("/db")
    public ResponseEntity<List<CyclingWorkout>> workoutsFromDb() {
        return ResponseEntity.ok(cyclingService.getWorkoutsFromDb());
    }

    @PostMapping("/sync")
    public ResponseEntity<Map<String, Object>> sync(
            @RequestParam(value = "days", required = false) Integer days,
            @RequestParam(value = "ftp", required = false) Integer ftp) {
        int lookbackDays = days != null && days > 0 ? days : defaultDays;
        return ResponseEntity.ok(cyclingService.syncCyclingWorkouts(lookbackDays, ftp));
    }

    @PostMapping("/ftp")
    public ResponseEntity<Map<String, Object>> updateFtp(@RequestParam("ftpWatts") int ftpWatts) {
        if (ftpWatts < 50 || ftpWatts > 600) {
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "detail", "FTP must be between 50 and 600 Watts."
            ));
        }
        return ResponseEntity.ok(cyclingService.updateFtp(ftpWatts));
    }
}
