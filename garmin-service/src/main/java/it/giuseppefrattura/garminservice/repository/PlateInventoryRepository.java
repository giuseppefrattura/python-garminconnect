package it.giuseppefrattura.garminservice.repository;

import it.giuseppefrattura.garminservice.model.PlateInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlateInventoryRepository extends JpaRepository<PlateInventory, Long> {
    Optional<PlateInventory> findTopByOrderByIdAsc();
}
