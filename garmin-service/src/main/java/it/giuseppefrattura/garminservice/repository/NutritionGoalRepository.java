package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.NutritionGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface NutritionGoalRepository extends JpaRepository<NutritionGoal, Long> {

    Optional<NutritionGoal> findTopByEffectiveDateLessThanEqualOrderByEffectiveDateDesc(LocalDate date);

    Optional<NutritionGoal> findByEffectiveDate(LocalDate effectiveDate);

    Optional<NutritionGoal> findTopByOrderByEffectiveDateDesc();
}
