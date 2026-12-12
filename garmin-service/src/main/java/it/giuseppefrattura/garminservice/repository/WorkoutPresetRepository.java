package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.WorkoutPreset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WorkoutPresetRepository extends JpaRepository<WorkoutPreset, Long> {
    List<WorkoutPreset> findAllByOrderByNameAsc();
}
