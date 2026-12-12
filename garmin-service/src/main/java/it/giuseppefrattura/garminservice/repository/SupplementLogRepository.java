package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.SupplementLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface SupplementLogRepository extends JpaRepository<SupplementLog, Long> {

    List<SupplementLog> findByLogDateOrderByCreatedAtAsc(LocalDate logDate);

    List<SupplementLog> findByLogDateBetweenOrderByLogDateAscCreatedAtAsc(LocalDate startDate, LocalDate endDate);

    void deleteBySupplementId(Long supplementId);
}
