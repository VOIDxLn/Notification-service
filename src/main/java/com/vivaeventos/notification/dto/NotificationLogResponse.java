package com.vivaeventos.notification.dto;

import com.vivaeventos.notification.entity.NotificationStatus;
import com.vivaeventos.notification.entity.NotificationType;
import lombok.Builder;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Respuesta de la API REST de consulta de notificaciones. */
@Data
@Builder
public class NotificationLogResponse {

    private UUID id;
    private String correlationId;
    private String recipientEmail;
    private String recipientName;
    private NotificationType notificationType;
    private String subject;
    private NotificationStatus status;
    private Integer attempts;
    private Integer maxAttempts;
    private OffsetDateTime lastAttemptAt;
    private OffsetDateTime sentAt;
    private String errorMessage;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
