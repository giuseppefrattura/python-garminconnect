package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.GymMachine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GymMachineRepository extends JpaRepository<GymMachine, Long> {
    List<GymMachine> findAllByOrderByMuscleGroupAscNameAsc();
}
