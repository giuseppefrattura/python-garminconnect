package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.Vo2MaxLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface Vo2MaxLogRepository extends JpaRepository<Vo2MaxLog, Long> {
    List<Vo2MaxLog> findAllByOrderByMeasuredDateAscIdAsc();
}
