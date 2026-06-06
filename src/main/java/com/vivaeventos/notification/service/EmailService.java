package com.vivaeventos.notification.service;

import com.vivaeventos.notification.dto.NotificationEvent;
import com.vivaeventos.notification.entity.NotificationLog;

public interface EmailService {

    /**
     * Envía el correo correspondiente al evento dado.
     * Lanza {@link com.vivaeventos.notification.exception.EmailDeliveryException}
     * si el envío falla tras los reintentos de Resilience4j.
     */
    void send(NotificationEvent event, NotificationLog notifLog);
}