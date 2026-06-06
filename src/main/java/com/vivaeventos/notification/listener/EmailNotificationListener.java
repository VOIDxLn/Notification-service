package com.vivaeventos.notification.listener;

import com.rabbitmq.client.Channel;
import com.vivaeventos.notification.dto.NotificationEvent;
import com.vivaeventos.notification.exception.EmailDeliveryException;
import com.vivaeventos.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Slf4j
@RequiredArgsConstructor
public class EmailNotificationListener {

    private final NotificationService notificationService;

    @RabbitListener(
            queues = "${rabbitmq.queue.email}",
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void onEmailNotification(
            NotificationEvent event,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {

        log.info("[LISTENER] Mensaje recibido tipo={} correlationId={}",
                event.getNotificationType(), event.getCorrelationId());

        try {
            notificationService.processEvent(event);
            channel.basicAck(deliveryTag, false);
            log.info("[LISTENER] ACK enviado correlationId={}", event.getCorrelationId());

        } catch (EmailDeliveryException ex) {
            log.warn("[LISTENER] NACK (email falló) correlationId={} → enviando a DLQ: {}",
                    event.getCorrelationId(), ex.getMessage());
            nack(channel, deliveryTag, false);

        } catch (Exception ex) {
            log.error("[LISTENER] NACK (error fatal) correlationId={}", event.getCorrelationId(), ex);
            nack(channel, deliveryTag, false);
        }
    }

    @RabbitListener(
            queues = "${rabbitmq.queue.dead-letter}",
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void onDeadLetter(
            NotificationEvent event,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {

        log.error("[DLQ] Mensaje muerto recibido tipo={} correlationId={} recipiente={}",
                event.getNotificationType(), event.getCorrelationId(), event.getRecipientEmail());

        try {
            channel.basicAck(deliveryTag, false);
        } catch (IOException e) {
            log.error("[DLQ] Error haciendo ACK en DLQ", e);
        }
    }

    private void nack(Channel channel, long deliveryTag, boolean requeue) {
        try {
            channel.basicNack(deliveryTag, false, requeue);
        } catch (IOException e) {
            log.error("[LISTENER] Error enviando NACK deliveryTag={}", deliveryTag, e);
        }
    }
}