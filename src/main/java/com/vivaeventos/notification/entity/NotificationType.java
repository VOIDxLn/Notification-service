package com.vivaeventos.notification.entity;

/**
 * Tipos de notificación que maneja el servicio.
 * Cada tipo mapea a un template Thymeleaf y un asunto predefinido.
 */
public enum NotificationType {

    /** Boleta comprada exitosamente — incluye QR. */
    TICKET_PURCHASED,

    /** Recordatorio del evento (enviado N horas antes). */
    EVENT_REMINDER,

    /** El evento fue cancelado por el organizador. */
    EVENT_CANCELLED,

    /** El evento cambió de fecha, lugar o condiciones. */
    EVENT_UPDATED,

    /** Pago fallido — se invita al usuario a reintentar. */
    PAYMENT_FAILED,

    /** Pago confirmado por la pasarela (callback asíncrono). */
    PAYMENT_CONFIRMED,

    /** Devolución procesada. */
    REFUND_PROCESSED
}
