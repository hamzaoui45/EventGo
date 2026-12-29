package tn.esprit.eventgo.customer;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    NewTopic customerEvents() {
        return TopicBuilder.name(CustomerService.TOPIC).partitions(1).replicas(1).build();
    }
}
