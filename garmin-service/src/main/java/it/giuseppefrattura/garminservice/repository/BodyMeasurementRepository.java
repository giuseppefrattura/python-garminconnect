package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.BodyMeasurement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BodyMeasurementRepository extends JpaRepository<BodyMeasurement, Long> {

    List<BodyMeasurement> findAllByOrderByMeasurementDateAsc();

    Optional<BodyMeasurement> findByMeasurementDate(LocalDate measurementDate);
}
