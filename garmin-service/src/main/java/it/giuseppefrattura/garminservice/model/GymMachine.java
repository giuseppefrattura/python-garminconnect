package it.giuseppefrattura.garminservice.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Gym machine with personal seat/pin settings and default working weight.
 */
@Entity
@Table(name = "gym_machines")
public class GymMachine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "muscle_group", nullable = false, length = 80)
    private String muscleGroup;

    @Column(name = "seat_setting", length = 60)
    private String seatSetting;

    @Column(name = "pin_setting", length = 60)
    private String pinSetting;

    @Column(name = "default_weight_kg", precision = 6, scale = 2)
    private BigDecimal defaultWeightKg;

    @Column(name = "notes", length = 400)
    private String notes;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public GymMachine() {
    }

    @PrePersist
    void onCreate() {
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getMuscleGroup() { return muscleGroup; }
    public void setMuscleGroup(String muscleGroup) { this.muscleGroup = muscleGroup; }
    public String getSeatSetting() { return seatSetting; }
    public void setSeatSetting(String seatSetting) { this.seatSetting = seatSetting; }
    public String getPinSetting() { return pinSetting; }
    public void setPinSetting(String pinSetting) { this.pinSetting = pinSetting; }
    public BigDecimal getDefaultWeightKg() { return defaultWeightKg; }
    public void setDefaultWeightKg(BigDecimal defaultWeightKg) { this.defaultWeightKg = defaultWeightKg; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
