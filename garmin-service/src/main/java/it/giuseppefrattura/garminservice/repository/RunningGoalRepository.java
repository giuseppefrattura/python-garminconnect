package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.RunningGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RunningGoalRepository extends JpaRepository<RunningGoal, Long> {
    List<RunningGoal> findAllByOrderByActiveDescPeriodTypeAscTitleAsc();
}
