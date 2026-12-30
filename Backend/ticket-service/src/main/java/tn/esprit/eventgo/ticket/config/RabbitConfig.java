package tn.esprit.eventgo.ticket.config;

import java.time.Duration;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.ContainerCustomizer;
import org.springframework.amqp.rabbit.listener.ConditionalRejectingErrorHandler;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.eventgo.ticket.messaging.PaymentResultListener;

/**
 * Un exchange par type d'événements, une file par service qui les lit. RabbitMQ jette un message sans file :
 * la file de notification-service est déclarée ici aussi, au cas où il n'a encore jamais démarré.
 */
@Configuration
public class RabbitConfig {

    public static final String PAYMENT_QUEUE = "ticket-service.payment-events";
    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);

    @Bean
    Declarables topology() {
        var payments = new FanoutExchange("payment-events");
        var paymentQueue = new Queue(PAYMENT_QUEUE);
        var reservations = new FanoutExchange(PaymentResultListener.TOPIC);
        var notifications = new Queue("notification-service." + PaymentResultListener.TOPIC);
        return new Declarables(payments, paymentQueue, BindingBuilder.bind(paymentQueue).to(payments),
                reservations, notifications, BindingBuilder.bind(notifications).to(reservations));
    }

    /**
     * Panne : on attend, puis RabbitMQ redonne le message, sans limite. Aucun événement n'est perdu,
     * même si le service s'arrête pendant l'attente.
     */
    @Bean
    ContainerCustomizer<SimpleMessageListenerContainer> retryAfterPause() {
        return container -> container.setErrorHandler(new ConditionalRejectingErrorHandler() {
            @Override
            public void handleError(Throwable t) {
                super.handleError(t);
                if (!(t.getCause() instanceof AmqpRejectAndDontRequeueException)) {
                    pause();
                }
            }
        });
    }

    private static void pause() {
        try {
            Thread.sleep(RETRY_DELAY.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
