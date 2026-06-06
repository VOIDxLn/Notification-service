package com.vivaeventos.notification.util;

import com.vivaeventos.notification.entity.NotificationType;
import org.springframework.stereotype.Component;

/**
 * Resuelve el nombre del template Thymeleaf y el asunto del correo
 * según el tipo de notificación.
 */
@Component
public class TemplateResolver {

    public record TemplateInfo(String templateName, String subject) {}

    public TemplateInfo resolve(NotificationType type) {
        return switch (type) {
            case TICKET_PURCHASED   -> new TemplateInfo("ticket-purchased",   "🎟 Tu boleta para {eventName} está lista");
            case EVENT_REMINDER     -> new TemplateInfo("event-reminder",     "⏰ Recuerda: {eventName} es mañana");
            case EVENT_CANCELLED    -> new TemplateInfo("event-cancelled",    "❌ {eventName} ha sido cancelado");
            case EVENT_UPDATED      -> new TemplateInfo("event-updated",      "📢 Cambios en {eventName}");
            case PAYMENT_FAILED     -> new TemplateInfo("payment-failed",     "⚠️ Tu pago no pudo procesarse");
            case PAYMENT_CONFIRMED  -> new TemplateInfo("payment-confirmed",  "✅ Pago confirmado para {eventName}");
            case REFUND_PROCESSED   -> new TemplateInfo("refund-processed",   "💸 Tu devolución ha sido procesada");
        };
    }

    /**
     * Reemplaza tokens tipo {eventName} en el asunto con los valores del payload.
     */
    public String resolveSubject(String subjectTemplate, java.util.Map<String, Object> vars) {
        if (vars == null) return subjectTemplate;
        String result = subjectTemplate;
        for (var entry : vars.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", String.valueOf(entry.getValue()));
        }
        return result;
    }
}
