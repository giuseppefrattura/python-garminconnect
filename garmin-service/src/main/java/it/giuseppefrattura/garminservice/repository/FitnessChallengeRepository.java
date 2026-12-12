package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.FitnessChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FitnessChallengeRepository extends JpaRepository<FitnessChallenge, Long> {
    List<FitnessChallenge> findAllByOrderByEndDateDescIdDesc();
}
