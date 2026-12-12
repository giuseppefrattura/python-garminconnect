package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.MealPlanEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MealPlanEntryRepository extends JpaRepository<MealPlanEntry, Long> {

    List<MealPlanEntry> findAllByOrderByDayOfWeekAscCreatedAtAsc();

    List<MealPlanEntry> findByDayOfWeekOrderByCreatedAtAsc(String dayOfWeek);
}
