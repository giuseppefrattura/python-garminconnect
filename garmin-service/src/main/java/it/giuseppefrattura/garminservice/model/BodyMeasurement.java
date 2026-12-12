package it.giuseppefrattura.garminservice.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Body circumference, weight, and blood pressure measurement logged at a checkup date.
 */
@Entity
@Table(name = "body_measurements")
public class BodyMeasurement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "measurement_date", nullable = false, unique = true)
    private LocalDate measurementDate;

    @Column(name = "arm_cm", precision = 5, scale = 1)
    private BigDecimal armCm;

    @Column(name = "chest_cm", precision = 5, scale = 1)
    private BigDecimal chestCm;

    @Column(name = "abdomen_cm", precision = 5, scale = 1)
    private BigDecimal abdomenCm;

    @Column(name = "hips_cm", precision = 5, scale = 1)
    private BigDecimal hipsCm;

    @Column(name = "upper_thigh_cm", precision = 5, scale = 1)
    private BigDecimal upperThighCm;

    @Column(name = "mid_thigh_cm", precision = 5, scale = 1)
    private BigDecimal midThighCm;

    @Column(name = "calf_cm", precision = 5, scale = 1)
    private BigDecimal calfCm;

    @Column(name = "weight_kg", precision = 6, scale = 3)
    private BigDecimal weightKg;

    @Column(name = "blood_pressure", length = 30)
    private String bloodPressure;

    @Column(name = "checkup_time", length = 10)
    private String checkupTime;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    public BodyMeasurement() {
    }

    @PrePersist
    void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDate getMeasurementDate() {
        return measurementDate;
    }

    public void setMeasurementDate(LocalDate measurementDate) {
        this.measurementDate = measurementDate;
    }

    public BigDecimal getArmCm() {
        return armCm;
    }

    public void setArmCm(BigDecimal armCm) {
        this.armCm = armCm;
    }

    public BigDecimal getChestCm() {
        return chestCm;
    }

    public void setChestCm(BigDecimal chestCm) {
        this.chestCm = chestCm;
    }

    public BigDecimal getAbdomenCm() {
        return abdomenCm;
    }

    public void setAbdomenCm(BigDecimal abdomenCm) {
        this.abdomenCm = abdomenCm;
    }

    public BigDecimal getHipsCm() {
        return hipsCm;
    }

    public void setHipsCm(BigDecimal hipsCm) {
        this.hipsCm = hipsCm;
    }

    public BigDecimal getUpperThighCm() {
        return upperThighCm;
    }

    public void setUpperThighCm(BigDecimal upperThighCm) {
        this.upperThighCm = upperThighCm;
    }

    public BigDecimal getMidThighCm() {
        return midThighCm;
    }

    public void setMidThighCm(BigDecimal midThighCm) {
        this.midThighCm = midThighCm;
    }

    public BigDecimal getCalfCm() {
        return calfCm;
    }

    public void setCalfCm(BigDecimal calfCm) {
        this.calfCm = calfCm;
    }

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(BigDecimal weightKg) {
        this.weightKg = weightKg;
    }

    public String getBloodPressure() {
        return bloodPressure;
    }

    public void setBloodPressure(String bloodPressure) {
        this.bloodPressure = bloodPressure;
    }

    public String getCheckupTime() {
        return checkupTime;
    }

    public void setCheckupTime(String checkupTime) {
        this.checkupTime = checkupTime;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
