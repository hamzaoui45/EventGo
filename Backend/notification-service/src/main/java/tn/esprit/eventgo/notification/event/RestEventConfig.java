package tn.esprit.eventgo.notification.event;

import java.time.Duration;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * La file "rest-events" garde les 1000 derniers appels REST de tous les services, pendant un jour.
 * Les six services la déclarent à l'identique : RabbitMQ refuse deux réglages différents.
 */
@Configuration
public class RestEventConfig {

    public static final String REST_EVENTS = "rest-events";

    @Bean
    Declarables restEvents() {
        var exchange = new TopicExchange(REST_EVENTS);
        var queue = QueueBuilder.durable(REST_EVENTS)
                .maxLength(1000L)
                .ttl((int) Duration.ofDays(1).toMillis())
                .build();
        return new Declarables(exchange, queue, BindingBuilder.bind(queue).to(exchange).with("#"));
    }
}
