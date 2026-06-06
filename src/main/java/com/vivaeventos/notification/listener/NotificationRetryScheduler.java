package com.vivaeventos.notification.listener;

import com.vivaeventos.notification.dto.NotificationEvent;
import com.vivaeventos.notification.entity.NotificationLog;
import com.vivaeventos.notification.exception.EmailDeliveryException;
import com.vivaeventos.notification.repository.NotificationLogRepository;
import com.vivaeventos.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class NotificationRetryScheduler {

    private final NotificationLogRepository repository;
    // ✅ Inyectamos la interfaz, no la clase concreta — evita dependencia circular
    private final NotificationService notificationService;

    @Scheduled(fixedDelayString = "${notification.retry.scheduler-delay-ms:60000}")
    @Transactional
    public void retryPendingNotifications() {
        List<NotificationLog> pending = repository.findPendingToRetry(OffsetDateTime.now());

        if (pending.isEmpty()) return;

        log.info("[RETRY_SCHEDULER] Procesando {} notificaciones pendientes", pending.size());

        for (NotificationLog notifLog : pending) {
            try {
                // ✅ Reconstruimos el evento y llamamos processEvent (método público de la interfaz)
                NotificationEvent event = buildEvent(notifLog);
                notificationService.processEvent(event);
                log.info("[RETRY_SCHEDULER] Reintento exitoso id={}", notifLog.getId());
            } catch (EmailDeliveryException ex) {
                log.warn("[RETRY_SCHEDULER] Reintento fallido id={} intento={}: {}",
                        notifLog.getId(), notifLog.getAttempts(), ex.getMessage());
            } catch (Exception ex) {
                log.error("[RETRY_SCHEDULER] Error inesperado id={}", notifLog.getId(), ex);
            }
        }

        int dead = repository.markExpiredAsDead(
                OffsetDateTime.now().minusHours(1), OffsetDateTime.now());
        if (dead > 0) {
            log.warn("[RETRY_SCHEDULER] {} notificaciones marcadas como DEAD", dead);
        }
    }

    private NotificationEvent buildEvent(NotificationLog notifLog) {
        return NotificationEvent.builder()
                .correlationId(notifLog.getCorrelationId())
                .recipientEmail(notifLog.getRecipientEmail())
                .recipientName(notifLog.getRecipientName())
                .notificationType(notifLog.getNotificationType())
                .templateVariables(notifLog.getPayload())
                .build();
    }
}