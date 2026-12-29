package tn.esprit.eventgo.payment;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    NewTopic paymentEvents() {
        return TopicBuilder.name(PaymentService.TOPIC).partitions(1).replicas(1).build();
    }
}
