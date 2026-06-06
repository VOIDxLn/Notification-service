package com.vivaeventos.notification.service.impl;

import com.vivaeventos.notification.dto.NotificationEvent;
import com.vivaeventos.notification.dto.NotificationLogResponse;
import com.vivaeventos.notification.dto.NotificationMapper;
import com.vivaeventos.notification.entity.NotificationLog;
import com.vivaeventos.notification.entity.NotificationStatus;
import com.vivaeventos.notification.exception.EmailDeliveryException;
import com.vivaeventos.notification.exception.NotificationNotFoundException;
import com.vivaeventos.notification.repository.NotificationLogRepository;
import com.vivaeventos.notification.service.EmailService;
import com.vivaeventos.notification.service.NotificationService;
import com.vivaeventos.notification.util.RetryDelayCalculator;
import com.vivaeventos.notification.util.TemplateResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationLogRepository repository;
    private final EmailService emailService;
    private final TemplateResolver templateResolver;
    private final RetryDelayCalculator retryDelayCalculator;
    private final NotificationMapper mapper;

    // ─── Procesamiento principal (llamado por el listener de RabbitMQ) ─────────

    @Override
    @Transactional
    public void processEvent(NotificationEvent event) {
        log.info("[NOTIFICATION] Procesando evento tipo={} correlationId={}",
                event.getNotificationType(), event.getCorrelationId());

        // 1. Resolver template y asunto
        TemplateResolver.TemplateInfo templateInfo =
                templateResolver.resolve(event.getNotificationType());
        String subject = templateResolver.resolveSubject(
                templateInfo.subject(), event.getTemplateVariables());

        // 2. Persistir el log antes de intentar enviar
        NotificationLog notifLog = NotificationLog.builder()
                .correlationId(event.getCorrelationId())
                .recipientEmail(event.getRecipientEmail())
                .recipientName(event.getRecipientName())
                .notificationType(event.getNotificationType())
                .subject(subject)
                .templateName(templateInfo.templateName())
                .status(NotificationStatus.PENDING)
                .payload(event.getTemplateVariables())
                .build();

        notifLog = repository.save(notifLog);

        // 3. Intentar envío
        attemptSend(event, notifLog);
    }

    // ─── Consultas ─────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<NotificationLogResponse> findByCorrelationId(String correlationId) {
        return repository.findByCorrelationIdOrderByCreatedAtDesc(correlationId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationLogResponse> findByStatus(NotificationStatus status, Pageable pageable) {
        return repository.findByStatus(status, pageable).map(mapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationLogResponse findById(UUID id) {
        return repository.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotificationNotFoundException(id));
    }

    // ─── Reintento manual (endpoint admin) ─────────────────────────────────────

    @Override
    @Transactional
    public NotificationLogResponse retryManual(UUID id) {
        NotificationLog notifLog = repository.findById(id)
                .orElseThrow(() -> new NotificationNotFoundException(id));

        // Si ya fue enviado no hay nada que reintentar
        if (notifLog.getStatus() == NotificationStatus.SENT) {
            log.warn("[NOTIFICATION][RETRY_MANUAL] Notificación {} ya fue enviada, se omite", id);
            return mapper.toResponse(notifLog);
        }

        // Resetear intentos para el reintento manual
        notifLog.setAttempts(0);
        notifLog.setStatus(NotificationStatus.PENDING);
        notifLog = repository.save(notifLog);

        NotificationEvent event = buildEventFromLog(notifLog);
        attemptSend(event, notifLog);

        return mapper.toResponse(repository.findById(id).orElseThrow());
    }

    // ─── Helpers de paquete (accesibles desde tests y scheduler) ───────────────

    /**
     * Intenta enviar el correo y actualiza el log con el resultado.
     * Si falla, calcula el próximo reintento con backoff exponencial.
     * El caller (listener de RabbitMQ o scheduler) decide el ACK/NACK.
     */
    void attemptSend(NotificationEvent event, NotificationLog notifLog) {
        notifLog.incrementAttempts();

        try {
            emailService.send(event, notifLog);
            notifLog.markAsSent();
            repository.save(notifLog);
            log.info("[NOTIFICATION] Enviada id={} correlationId={}",
                    notifLog.getId(), event.getCorrelationId());

        } catch (EmailDeliveryException ex) {
            notifLog.markAsFailed(ex.getMessage());
            notifLog.setNextRetryAt(retryDelayCalculator.nextRetryAt(notifLog.getAttempts()));
            repository.save(notifLog);

            log.warn("[NOTIFICATION] Fallo intento={} id={} correlationId={} nextRetry={}",
                    notifLog.getAttempts(), notifLog.getId(),
                    event.getCorrelationId(), notifLog.getNextRetryAt());

            // Re-lanzamos para que el listener haga NACK → RabbitMQ reencola
            throw ex;
        }
    }

    private NotificationEvent buildEventFromLog(NotificationLog notifLog) {
        return NotificationEvent.builder()
                .correlationId(notifLog.getCorrelationId())
                .recipientEmail(notifLog.getRecipientEmail())
                .recipientName(notifLog.getRecipientName())
                .notificationType(notifLog.getNotificationType())
                .templateVariables(notifLog.getPayload())
                .build();
    }
}