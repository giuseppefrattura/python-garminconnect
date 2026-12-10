package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.CyclingWorkout;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CyclingWorkoutRepository extends JpaRepository<CyclingWorkout, Long> {

    Optional<CyclingWorkout> findByGarminActivityId(Long garminActivityId);

    Optional<CyclingWorkout> findByStravaActivityId(Long stravaActivityId);

    List<CyclingWorkout> findAllByOrderByWorkoutDateDescWorkoutTimeDesc();
}
