package com.vivaeventos.notification.service.impl;

import com.vivaeventos.notification.dto.NotificationEvent;
import com.vivaeventos.notification.entity.NotificationLog;
import com.vivaeventos.notification.exception.EmailDeliveryException;
import com.vivaeventos.notification.service.EmailService;
import com.vivaeventos.notification.util.TemplateResolver;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final TemplateResolver templateResolver;

    @Value("${notification.mail.from}")
    private String fromAddress;

    @Value("${notification.mail.from-name}")
    private String fromName;

    @Override
    @CircuitBreaker(name = "emailSender", fallbackMethod = "emailFallback")
    @Retry(name = "emailSender")
    public void send(NotificationEvent event, NotificationLog notifLog) {
        log.info("[EMAIL] Enviando tipo={} correlationId={} a={}",
                event.getNotificationType(), event.getCorrelationId(), event.getRecipientEmail());

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name()
            );

            helper.setFrom(fromAddress, fromName);
            helper.setTo(event.getRecipientEmail());
            helper.setSubject(notifLog.getSubject());

            String html = buildHtml(
                    notifLog.getTemplateName(),
                    event.getTemplateVariables(),
                    event.getRecipientName()
            );
            helper.setText(html, true);

            mailSender.send(message);
            log.info("[EMAIL] Enviado exitosamente correlationId={}", event.getCorrelationId());

        } catch (MailException | MessagingException ex) {
            log.error("[EMAIL] Fallo al enviar correlationId={}: {}", event.getCorrelationId(), ex.getMessage());
            throw new EmailDeliveryException("Fallo SMTP: " + ex.getMessage(), ex);
        } catch (Exception ex) {
            log.error("[EMAIL] Error inesperado correlationId={}", event.getCorrelationId(), ex);
            throw new EmailDeliveryException("Error inesperado al enviar correo", ex);
        }
    }

    @SuppressWarnings("unused")
    private void emailFallback(NotificationEvent event, NotificationLog notifLog, Throwable ex) {
        log.error("[EMAIL][FALLBACK] Circuito abierto o reintentos agotados. correlationId={} error={}",
                event.getCorrelationId(), ex.getMessage());
        throw new EmailDeliveryException(
                "Servicio de correo no disponible (circuit breaker abierto): " + ex.getMessage(), ex);
    }

    private String buildHtml(String templateName, Map<String, Object> variables, String recipientName) {
        Context ctx = new Context(Locale.of("es", "CO"));
        ctx.setVariable("recipientName", recipientName != null ? recipientName : "");
        if (variables != null) {
            variables.forEach(ctx::setVariable);
        }
        return templateEngine.process(templateName, ctx);
    }
}