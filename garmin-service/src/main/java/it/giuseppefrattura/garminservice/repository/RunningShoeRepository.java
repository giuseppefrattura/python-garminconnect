package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.RunningShoe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RunningShoeRepository extends JpaRepository<RunningShoe, Long> {
    List<RunningShoe> findAllByOrderByRetiredAscActiveDescNameAsc();
}
