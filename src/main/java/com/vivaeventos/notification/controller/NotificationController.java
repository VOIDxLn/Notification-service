package com.vivaeventos.notification.controller;

import com.vivaeventos.notification.dto.NotificationLogResponse;
import com.vivaeventos.notification.entity.NotificationStatus;
import com.vivaeventos.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * API REST del notification-service.
 *
 * Expone endpoints para:
 *  - Trazabilidad por correlationId (soporte al cliente)
 *  - Monitoreo de notificaciones por estado
 *  - Reintento manual de notificaciones fallidas
 *
 * No expone endpoint de envío directo: los envíos siempre van por la cola.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Slf4j
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * GET /api/v1/notifications/{id}
     * Detalle de una notificación por su id interno.
     */
    @GetMapping("/{id}")
    public ResponseEntity<NotificationLogResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(notificationService.findById(id));
    }

    /**
     * GET /api/v1/notifications/correlation/{correlationId}
     * Historial de notificaciones de una orden, ticket o evento.
     * Usado por soporte para reconstruir "qué se le envió al cliente y cuándo".
     */
    @GetMapping("/correlation/{correlationId}")
    public ResponseEntity<List<NotificationLogResponse>> findByCorrelationId(
            @PathVariable String correlationId) {
        return ResponseEntity.ok(notificationService.findByCorrelationId(correlationId));
    }

    /**
     * GET /api/v1/notifications?status=DEAD&page=0&size=20
     * Listado paginado de notificaciones filtradas por estado.
     * Útil para monitoreo y alertas de operaciones.
     */
    @GetMapping
    public ResponseEntity<Page<NotificationLogResponse>> findByStatus(
            @RequestParam(defaultValue = "PENDING") NotificationStatus status,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(notificationService.findByStatus(status, pageable));
    }

    /**
     * POST /api/v1/notifications/{id}/retry
     * Reintento manual de una notificación en estado DEAD o FAILED.
     * Solo accesible por rol ADMIN (seguridad configurada en SecurityConfig).
     */
    @PostMapping("/{id}/retry")
    public ResponseEntity<NotificationLogResponse> retryManual(@PathVariable UUID id) {
        log.info("[CONTROLLER] Reintento manual solicitado id={}", id);
        return ResponseEntity.ok(notificationService.retryManual(id));
    }
}
