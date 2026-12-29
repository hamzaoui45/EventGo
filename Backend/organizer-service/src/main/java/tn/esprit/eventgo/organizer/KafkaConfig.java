package tn.esprit.eventgo.organizer;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    NewTopic organizerEvents() {
        return TopicBuilder.name(OrganizerService.TOPIC).partitions(1).replicas(1).build();
    }
}
