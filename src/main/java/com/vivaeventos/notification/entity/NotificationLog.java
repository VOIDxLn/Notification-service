package com.vivaeventos.notification.entity;

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Registro persistente de cada notificación.
 * Funciona como auditoría completa: "qué se intentó enviar, cuántas veces,
 * cuándo falló y por qué", tal como lo exige el gerente de VivaEventos.
 */
@Entity
@Table(name = "notification_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** ID de correlación: orden, ticket, evento externo. */
    @Column(name = "correlation_id", nullable = false, length = 100)
    private String correlationId;

    @Column(name = "recipient_email", nullable = false)
    private String recipientEmail;

    @Column(name = "recipient_name")
    private String recipientName;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 50)
    private NotificationType notificationType;

    @Column(name = "subject", nullable = false, length = 500)
    private String subject;

    @Column(name = "template_name", nullable = false, length = 100)
    private String templateName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private NotificationStatus status = NotificationStatus.PENDING;

    @Column(name = "attempts", nullable = false)
    @Builder.Default
    private Integer attempts = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 5;

    @Column(name = "last_attempt_at")
    private OffsetDateTime lastAttemptAt;

    @Column(name = "next_retry_at")
    private OffsetDateTime nextRetryAt;

    @Column(name = "sent_at")
    private OffsetDateTime sentAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /**
     * Payload completo del evento original (JSONB).
     * Permite reproducir el envío sin depender del servicio origen.
     */
    @Type(JsonBinaryType.class)
    @Column(name = "payload", columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    // ─── Métodos de dominio ───────────────────────────────────────────────────

    public void incrementAttempts() {
        this.attempts++;
        this.lastAttemptAt = OffsetDateTime.now();
    }

    public boolean hasExceededMaxAttempts() {
        return this.attempts >= this.maxAttempts;
    }

    public void markAsSent() {
        this.status = NotificationStatus.SENT;
        this.sentAt = OffsetDateTime.now();
        this.errorMessage = null;
    }

    public void markAsFailed(String errorMessage) {
        this.errorMessage = errorMessage;
        if (hasExceededMaxAttempts()) {
            this.status = NotificationStatus.DEAD;
        } else {
            this.status = NotificationStatus.PENDING;
        }
    }
}
