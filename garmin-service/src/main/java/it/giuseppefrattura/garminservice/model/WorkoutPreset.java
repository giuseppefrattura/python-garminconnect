package it.giuseppefrattura.garminservice.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/**
 * Reusable strength workout template/preset with exercises JSON and target rest interval.
 */
@Entity
@Table(name = "workout_presets")
public class WorkoutPreset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 400)
    private String description;

    @Column(name = "rest_seconds", nullable = false)
    private Integer restSeconds = 90;

    @Column(name = "exercises_json", nullable = false, length = 4000)
    private String exercisesJson;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public WorkoutPreset() {
    }

    @PrePersist
    void onCreate() {
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getRestSeconds() { return restSeconds; }
    public void setRestSeconds(Integer restSeconds) { this.restSeconds = restSeconds; }
    public String getExercisesJson() { return exercisesJson; }
    public void setExercisesJson(String exercisesJson) { this.exercisesJson = exercisesJson; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
