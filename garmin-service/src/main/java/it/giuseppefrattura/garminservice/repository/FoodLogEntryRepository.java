package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface FoodLogEntryRepository extends JpaRepository<FoodLogEntry, Long> {

    List<FoodLogEntry> findByEntryDateOrderByCreatedAtAsc(LocalDate entryDate);

    List<FoodLogEntry> findByEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(LocalDate startDate, LocalDate endDate);
}
