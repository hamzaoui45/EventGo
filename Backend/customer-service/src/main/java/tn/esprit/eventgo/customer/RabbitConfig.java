package tn.esprit.eventgo.customer;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * L'exchange de ce service et les files de ses consommateurs. RabbitMQ jette un message sans file :
 * les déclarer ici aussi garde les événements même si un consommateur n'a encore jamais démarré.
 */
@Configuration
public class RabbitConfig {

    @Bean
    Declarables customerEvents() {
        var exchange = new FanoutExchange(CustomerService.TOPIC);
        var notifications = new Queue("notification-service.customer-events");
        return new Declarables(exchange, notifications,
                BindingBuilder.bind(notifications).to(exchange));
    }
}
