// ✅ Paquete corregido: debe coincidir con NotificationServiceImpl
package com.vivaeventos.notification.service.impl;

import com.vivaeventos.notification.dto.NotificationEvent;
import com.vivaeventos.notification.dto.NotificationLogResponse;
import com.vivaeventos.notification.dto.NotificationMapper;
import com.vivaeventos.notification.entity.NotificationLog;
import com.vivaeventos.notification.entity.NotificationStatus;
import com.vivaeventos.notification.entity.NotificationType;
import com.vivaeventos.notification.exception.EmailDeliveryException;
import com.vivaeventos.notification.exception.NotificationNotFoundException;
import com.vivaeventos.notification.repository.NotificationLogRepository;
import com.vivaeventos.notification.service.EmailService; // ✅ import explícito necesario ahora
import com.vivaeventos.notification.util.RetryDelayCalculator;
import com.vivaeventos.notification.util.TemplateResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationService – Tests unitarios")
class NotificationServiceTest {

    @Mock private NotificationLogRepository repository;
    @Mock private EmailService emailService;       // ✅ resuelto con import explícito
    @Mock private TemplateResolver templateResolver;
    @Mock private RetryDelayCalculator retryDelayCalculator;
    @Mock private NotificationMapper mapper;

    @InjectMocks
    private NotificationServiceImpl service;

    private NotificationEvent sampleEvent;

    @BeforeEach
    void setUp() {
        sampleEvent = NotificationEvent.builder()
                .correlationId("ord-001")
                .recipientEmail("juan@test.com")
                .recipientName("Juan")
                .notificationType(NotificationType.TICKET_PURCHASED)
                .templateVariables(Map.of("eventName", "Festival Rock", "ticketCode", "QR-123"))
                .build();

        when(templateResolver.resolve(any()))
                .thenReturn(new TemplateResolver.TemplateInfo(
                        "email/ticket-purchased", "Tu boleta para {eventName} está lista"));
        when(templateResolver.resolveSubject(anyString(), any()))
                .thenReturn("Tu boleta para Festival Rock está lista");
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("processEvent: envío exitoso → estado SENT")
    void processEvent_success() {
        doNothing().when(emailService).send(any(), any());

        service.processEvent(sampleEvent);

        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(repository, atLeast(2)).save(captor.capture());

        boolean hasSent = captor.getAllValues().stream()
                .anyMatch(l -> l.getStatus() == NotificationStatus.SENT);
        assertThat(hasSent).isTrue();
    }

    @Test
    @DisplayName("processEvent: fallo SMTP → estado PENDING con next_retry_at")
    void processEvent_emailFailure_pendingWithRetry() {
        doThrow(new EmailDeliveryException("SMTP error"))
                .when(emailService).send(any(), any());
        when(retryDelayCalculator.nextRetryAt(anyInt()))
                .thenReturn(OffsetDateTime.now().plusSeconds(2));

        assertThatThrownBy(() -> service.processEvent(sampleEvent))
                .isInstanceOf(EmailDeliveryException.class);

        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(repository, atLeast(1)).save(captor.capture());

        NotificationLog lastSaved = captor.getAllValues()
                .get(captor.getAllValues().size() - 1);
        assertThat(lastSaved.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(lastSaved.getAttempts()).isEqualTo(1);
    }

    @Test
    @DisplayName("findByCorrelationId: delega en repositorio correctamente")
    void findByCorrelationId_delegatesToRepo() {
        when(repository.findByCorrelationIdOrderByCreatedAtDesc("ord-001"))
                .thenReturn(List.of());

        var result = service.findByCorrelationId("ord-001");

        assertThat(result).isEmpty();
        verify(repository).findByCorrelationIdOrderByCreatedAtDesc("ord-001");
    }

    @Test
    @DisplayName("findById: lanza excepción si no existe")
    void findById_notFound() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(id))
                .isInstanceOf(NotificationNotFoundException.class);
    }

    @Test
    @DisplayName("retryManual: no reintenta si ya está SENT")
    void retryManual_alreadySent_skips() {
        UUID id = UUID.randomUUID();
        NotificationLog sentLog = NotificationLog.builder()
                .id(id)
                .status(NotificationStatus.SENT)
                .correlationId("ord-001")
                .recipientEmail("juan@test.com")
                .notificationType(NotificationType.TICKET_PURCHASED)
                .subject("Asunto")
                .templateName("email/ticket-purchased")
                .build();

        when(repository.findById(id)).thenReturn(Optional.of(sentLog));
        when(mapper.toResponse(any())).thenReturn(NotificationLogResponse.builder()
                .status(NotificationStatus.SENT).build());

        var response = service.retryManual(id);

        assertThat(response.getStatus()).isEqualTo(NotificationStatus.SENT);
        verify(emailService, never()).send(any(), any());
    }
}