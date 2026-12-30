package tn.esprit.eventgo.notification.event;

import java.time.Duration;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.ContainerCustomizer;
import org.springframework.amqp.rabbit.listener.ConditionalRejectingErrorHandler;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.eventgo.notification.NotificationProperties;

/** Pour chaque type d'événements : une file pour ce service, et une file "-dlq" pour les messages invalides. */
@Configuration
@RequiredArgsConstructor
public class RabbitConfig {

    static final String DEAD_LETTER_SUFFIX = "-dlq";
    private static final String QUEUE_PREFIX = "notification-service.";
    private static final Duration RETRY_DELAY = Duration.ofSeconds(5);

    private final NotificationProperties props;

    /** Les files lues par EventListener. */
    public String[] queueNames() {
        return props.topics().stream().map(t -> QUEUE_PREFIX + t).toArray(String[]::new);
    }

    @Bean
    Declarables topology() {
        var all = new ArrayList<Declarable>();
        for (String topic : props.topics()) {
            var exchange = new FanoutExchange(topic);
            var queue = new Queue(QUEUE_PREFIX + topic);
            all.add(exchange);
            all.add(queue);
            all.add(BindingBuilder.bind(queue).to(exchange));
            all.add(new Queue(topic + DEAD_LETTER_SUFFIX));
        }
        return new Declarables(all);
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
