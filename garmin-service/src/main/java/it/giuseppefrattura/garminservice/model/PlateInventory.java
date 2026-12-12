package it.giuseppefrattura.garminservice.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Owned barbell weight and pair counts of gym plates for loading calculations.
 */
@Entity
@Table(name = "plate_inventory")
public class PlateInventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "barbell_weight_kg", nullable = false, precision = 5, scale = 2)
    private BigDecimal barbellWeightKg = new BigDecimal("20.00");

    @Column(name = "plates_json", nullable = false, length = 2000)
    private String platesJson;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    public PlateInventory() {
    }

    @PrePersist
    @PreUpdate
    void onSave() {
        this.updatedAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public BigDecimal getBarbellWeightKg() { return barbellWeightKg; }
    public void setBarbellWeightKg(BigDecimal barbellWeightKg) { this.barbellWeightKg = barbellWeightKg; }
    public String getPlatesJson() { return platesJson; }
    public void setPlatesJson(String platesJson) { this.platesJson = platesJson; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
