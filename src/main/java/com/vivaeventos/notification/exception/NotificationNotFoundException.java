package com.vivaeventos.notification.exception;

import java.util.UUID;

public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException(UUID id) {
        super("Notificación no encontrada con id: " + id);
    }

    public NotificationNotFoundException(String message) {
        super(message);
    }
}
