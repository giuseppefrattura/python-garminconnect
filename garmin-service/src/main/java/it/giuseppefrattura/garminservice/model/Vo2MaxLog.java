package it.giuseppefrattura.garminservice.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Historical VO2 Max and resting heart-rate snapshot.
 */
@Entity
@Table(name = "vo2_max_logs")
public class Vo2MaxLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "measured_date", nullable = false)
    private LocalDate measuredDate;

    @Column(name = "vo2_max", nullable = false, precision = 5, scale = 2)
    private BigDecimal vo2Max;

    @Column(name = "resting_hr")
    private Integer restingHr;

    @Column(name = "source", length = 40)
    private String source = "GARMIN";

    @Column(name = "notes", length = 300)
    private String notes;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public Vo2MaxLog() {
    }

    @PrePersist
    void onCreate() {
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDate getMeasuredDate() { return measuredDate; }
    public void setMeasuredDate(LocalDate measuredDate) { this.measuredDate = measuredDate; }
    public BigDecimal getVo2Max() { return vo2Max; }
    public void setVo2Max(BigDecimal vo2Max) { this.vo2Max = vo2Max; }
    public Integer getRestingHr() { return restingHr; }
    public void setRestingHr(Integer restingHr) { this.restingHr = restingHr; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
