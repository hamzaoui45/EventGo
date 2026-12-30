package tn.esprit.eventgo.payment;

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
    Declarables paymentEvents() {
        var exchange = new FanoutExchange(PaymentService.TOPIC);
        var tickets = new Queue("ticket-service.payment-events");
        var notifications = new Queue("notification-service.payment-events");
        return new Declarables(exchange, tickets, notifications,
                BindingBuilder.bind(tickets).to(exchange),
                BindingBuilder.bind(notifications).to(exchange));
    }
}
