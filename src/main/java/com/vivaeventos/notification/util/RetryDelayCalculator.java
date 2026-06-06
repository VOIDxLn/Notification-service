package com.vivaeventos.notification.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;

/**
 * Calcula el próximo instante de reintento usando backoff exponencial.
 *
 * Ejemplo con initialDelayMs=1000, multiplier=2.0:
 *   intento 1 →  1 s
 *   intento 2 →  2 s
 *   intento 3 →  4 s
 *   intento 4 →  8 s
 *   intento 5 → 16 s  (o maxDelayMs si se supera)
 */
@Component
public class RetryDelayCalculator {

    @Value("${notification.retry.initial-delay-ms:1000}")
    private long initialDelayMs;

    @Value("${notification.retry.multiplier:2.0}")
    private double multiplier;

    @Value("${notification.retry.max-delay-ms:60000}")
    private long maxDelayMs;

    public OffsetDateTime nextRetryAt(int currentAttempts) {
        long delay = (long) (initialDelayMs * Math.pow(multiplier, currentAttempts));
        delay = Math.min(delay, maxDelayMs);
        return OffsetDateTime.now().plusNanos(delay * 1_000_000L);
    }
}
