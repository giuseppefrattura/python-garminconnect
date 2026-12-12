package it.giuseppefrattura.garminservice.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Running shoe tracked for mileage rotation and wear alerts.
 */
@Entity
@Table(name = "running_shoes")
public class RunningShoe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "brand", length = 100)
    private String brand;

    @Column(name = "initial_km", nullable = false, precision = 8, scale = 2)
    private BigDecimal initialKm = BigDecimal.ZERO;

    @Column(name = "logged_km", nullable = false, precision = 8, scale = 2)
    private BigDecimal loggedKm = BigDecimal.ZERO;

    @Column(name = "max_km", nullable = false, precision = 8, scale = 2)
    private BigDecimal maxKm = new BigDecimal("650.00");

    @Column(name = "active", nullable = false)
    private Boolean active = Boolean.TRUE;

    @Column(name = "retired", nullable = false)
    private Boolean retired = Boolean.FALSE;

    @Column(name = "notes", length = 400)
    private String notes;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public RunningShoe() {
    }

    @PrePersist
    void onCreate() {
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public BigDecimal getInitialKm() { return initialKm; }
    public void setInitialKm(BigDecimal initialKm) { this.initialKm = initialKm; }
    public BigDecimal getLoggedKm() { return loggedKm; }
    public void setLoggedKm(BigDecimal loggedKm) { this.loggedKm = loggedKm; }
    public BigDecimal getMaxKm() { return maxKm; }
    public void setMaxKm(BigDecimal maxKm) { this.maxKm = maxKm; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Boolean getRetired() { return retired; }
    public void setRetired(Boolean retired) { this.retired = retired; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
