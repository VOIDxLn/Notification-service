package com.vivaeventos.notification.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configura los exchanges, colas y bindings de RabbitMQ.
 *
 * Patrón Dead-Letter Queue (DLQ):
 * ─ vivaeventos.notifications.exchange  →  email.queue  (TTL / DLX configurados)
 * ─ vivaeventos.notifications.dlx       →  email.dlq    (mensajes que superan max-retries)
 *
 * Si el servicio de notificaciones cae, los mensajes quedan en la cola de RabbitMQ
 * y se procesan al reiniciar, garantizando resiliencia sin bloquear la compra.
 */
@Configuration
public class RabbitMQConfig {

    @Value("${rabbitmq.exchange.notifications}")
    private String notificationsExchange;

    @Value("${rabbitmq.exchange.dead-letter}")
    private String deadLetterExchange;

    @Value("${rabbitmq.queue.email}")
    private String emailQueue;

    @Value("${rabbitmq.queue.dead-letter}")
    private String deadLetterQueue;

    @Value("${rabbitmq.routing-key.email}")
    private String emailRoutingKey;

    @Value("${rabbitmq.routing-key.dead-letter}")
    private String deadLetterRoutingKey;

    @Value("${notification.queue.ttl-ms:86400000}")
    private int messageTtlMs;

    // ─── Exchanges ────────────────────────────────────────────────────────────

    @Bean
    public DirectExchange notificationsExchange() {
        return ExchangeBuilder.directExchange(notificationsExchange)
                .durable(true)
                .build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(deadLetterExchange)
                .durable(true)
                .build();
    }

    // ─── Colas ────────────────────────────────────────────────────────────────

    /**
     * Cola principal con configuración DLQ:
     * - x-dead-letter-exchange: cuando un mensaje es rechazado (NACK sin requeue)
     *   se enruta automáticamente al DLX.
     * - x-message-ttl: TTL de 24 h para mensajes que nadie consume.
     */
    @Bean
    public Queue emailQueue() {
        return QueueBuilder.durable(emailQueue)
                .withArgument("x-dead-letter-exchange", deadLetterExchange)
                .withArgument("x-dead-letter-routing-key", deadLetterRoutingKey)
                .withArgument("x-message-ttl", messageTtlMs)
                .build();
    }

    /** Cola de mensajes muertos (DLQ) — para inspección manual y alertas. */
    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(deadLetterQueue).build();
    }

    // ─── Bindings ─────────────────────────────────────────────────────────────

    @Bean
    public Binding emailBinding() {
        return BindingBuilder.bind(emailQueue())
                .to(notificationsExchange())
                .with(emailRoutingKey);
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue())
                .to(deadLetterExchange())
                .with(deadLetterRoutingKey);
    }

    // ─── Serialización JSON ───────────────────────────────────────────────────

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }

    /**
     * Factory del listener con acknowledge-mode MANUAL:
     * el listener hace ACK sólo si el procesamiento fue exitoso.
     * En caso de fallo controlado se hace NACK para reencolar o enviar a DLQ.
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter());
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setPrefetchCount(10);
        return factory;
    }
}
