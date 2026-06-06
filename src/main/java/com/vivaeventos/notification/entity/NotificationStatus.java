package com.vivaeventos.notification.entity;

/**
 * Estados del ciclo de vida de una notificación.
 *
 * PENDING  → en espera de envío o de próximo reintento
 * SENT     → entregada al servidor SMTP exitosamente
 * FAILED   → último intento falló pero aún quedan reintentos (estado transitorio)
 * DEAD     → agotó todos los intentos, requiere intervención manual
 */
public enum NotificationStatus {
    PENDING,
    SENT,
    FAILED,
    DEAD
}
