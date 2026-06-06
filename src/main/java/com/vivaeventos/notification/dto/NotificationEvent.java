package com.vivaeventos.notification.dto;

import com.vivaeventos.notification.entity.NotificationType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Evento de notificación que viaja por RabbitMQ.
 *
 * Lo publican otros microservicios (order-service, payment-service, event-service)
 * con el routing-key correcto. El notification-service solo consume y procesa.
 *
 * Ejemplo de mensaje JSON publicado por order-service:
 * {
 *   "correlationId": "ord-2024-001",
 *   "recipientEmail": "juan@example.com",
 *   "recipientName": "Juan Pérez",
 *   "notificationType": "TICKET_PURCHASED",
 *   "templateVariables": {
 *     "eventName": "Festival Rock 2025",
 *     "ticketCode": "QR-XYZ-123",
 *     "eventDate": "2025-08-20",
 *     "venue": "Parque El Country, Bogotá",
 *     "ticketType": "VIP"
 *   }
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationEvent {

    /**
     * ID de correlación del recurso que origina la notificación.
     * Ejemplos: "ord-2024-001", "ticket-uuid", "event-uuid".
     */
    @NotBlank
    private String correlationId;

    @NotBlank
    @Email
    private String recipientEmail;

    private String recipientName;

    @NotNull
    private NotificationType notificationType;

    /**
     * Variables que se inyectan en el template Thymeleaf.
     * El contrato de variables depende del tipo de notificación:
     *   - TICKET_PURCHASED → eventName, ticketCode, eventDate, venue, ticketType
     *   - EVENT_CANCELLED  → eventName, cancellationReason, refundPolicy
     *   - EVENT_REMINDER   → eventName, eventDate, venue, ticketCode
     *   - PAYMENT_FAILED   → orderId, amount, retryUrl
     *   - PAYMENT_CONFIRMED→ orderId, amount, eventName
     *   - REFUND_PROCESSED → orderId, amount, bankDays
     */
    private Map<String, Object> templateVariables;
}
