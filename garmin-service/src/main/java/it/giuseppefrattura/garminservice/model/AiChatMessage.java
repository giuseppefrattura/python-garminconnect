package it.giuseppefrattura.garminservice.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/**
 * Stored message in the AI fitness & nutrition coach conversation history.
 */
@Entity
@Table(name = "ai_chat_messages")
public class AiChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "role", nullable = false, length = 20)
    private String role;

    @Column(name = "coach_mode", length = 30)
    private String coachMode = "GENERAL";

    @Column(name = "content", nullable = false, length = 4000)
    private String content;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public AiChatMessage() {
    }

    @PrePersist
    void onCreate() {
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getCoachMode() { return coachMode; }
    public void setCoachMode(String coachMode) { this.coachMode = coachMode; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
