package com.vivaeventos.notification.service;

import com.vivaeventos.notification.dto.NotificationEvent;
import com.vivaeventos.notification.dto.NotificationLogResponse;
import com.vivaeventos.notification.entity.NotificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface NotificationService {

    /**
     * Procesa un evento recibido de la cola: persiste, envía y actualiza el log.
     * Punto de entrada para el listener de RabbitMQ.
     */
    void processEvent(NotificationEvent event);

    /** Recupera el historial de notificaciones asociadas a un correlationId (trazabilidad). */
    List<NotificationLogResponse> findByCorrelationId(String correlationId);

    /** Paginación de notificaciones filtradas por estado (para monitoreo y alertas). */
    Page<NotificationLogResponse> findByStatus(NotificationStatus status, Pageable pageable);

    /** Consulta individual por id. */
    NotificationLogResponse findById(UUID id);

    /** Reintenta manualmente una notificación en estado DEAD o FAILED. */
    NotificationLogResponse retryManual(UUID id);
}
