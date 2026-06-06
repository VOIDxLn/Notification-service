package com.vivaeventos.notification.dto;

import com.vivaeventos.notification.entity.NotificationLog;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-06-05T23:39:11-0500",
    comments = "version: 1.5.5.Final, compiler: javac, environment: Java 21.0.10 (Eclipse Adoptium)"
)
@Component
public class NotificationMapperImpl implements NotificationMapper {

    @Override
    public NotificationLogResponse toResponse(NotificationLog log) {
        if ( log == null ) {
            return null;
        }

        NotificationLogResponse.NotificationLogResponseBuilder notificationLogResponse = NotificationLogResponse.builder();

        notificationLogResponse.id( log.getId() );
        notificationLogResponse.correlationId( log.getCorrelationId() );
        notificationLogResponse.recipientEmail( log.getRecipientEmail() );
        notificationLogResponse.recipientName( log.getRecipientName() );
        notificationLogResponse.notificationType( log.getNotificationType() );
        notificationLogResponse.subject( log.getSubject() );
        notificationLogResponse.status( log.getStatus() );
        notificationLogResponse.attempts( log.getAttempts() );
        notificationLogResponse.maxAttempts( log.getMaxAttempts() );
        notificationLogResponse.lastAttemptAt( log.getLastAttemptAt() );
        notificationLogResponse.sentAt( log.getSentAt() );
        notificationLogResponse.errorMessage( log.getErrorMessage() );
        notificationLogResponse.createdAt( log.getCreatedAt() );
        notificationLogResponse.updatedAt( log.getUpdatedAt() );

        return notificationLogResponse.build();
    }
}
