package tn.esprit.eventgo.notification.event;

import java.util.ArrayList;
import java.util.List;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.listener.api.RabbitListenerErrorHandler;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    static final String EXCHANGE = "eventgo.events";

    // Après rollback, espacer les remises en file en cas de panne temporaire.
    @Bean
    RabbitListenerErrorHandler retryAfterFailure() {
        return (raw, channel, converted, failure) -> {
            if (!(failure.getCause() instanceof AmqpRejectAndDontRequeueException)) {
                try {
                    Thread.sleep(5_000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
            throw failure;
        };
    }

    // Déclaration idempotente des files nécessaires, même si le consommateur est hors ligne.
    @Bean
    Declarables eventRoutes() {
        var exchange = new DirectExchange(EXCHANGE);
        List<Declarable> routes = new ArrayList<>();
        routes.add(exchange);
        bind(routes, exchange, "notification.payment", "payment-events");
        bind(routes, exchange, "notification.reservation", "reservation-events");
        bind(routes, exchange, "notification.customer", "customer-events");
        bind(routes, exchange, "notification.organizer", "organizer-events");
        return new Declarables(routes);
    }

    private static void bind(List<Declarable> routes, DirectExchange exchange, String name, String key) {
        Queue dead = QueueBuilder.durable(name + ".dlq").build();
        Queue queue = QueueBuilder.durable(name).classic()
                .deadLetterExchange("").deadLetterRoutingKey(dead.getName()).build();
        routes.add(dead);
        routes.add(queue);
        routes.add(BindingBuilder.bind(queue).to(exchange).with(key));
    }
}
