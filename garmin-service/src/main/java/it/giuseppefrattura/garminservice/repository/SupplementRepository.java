package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.Supplement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupplementRepository extends JpaRepository<Supplement, Long> {

    List<Supplement> findAllByOrderByActiveDescNameAsc();
}
