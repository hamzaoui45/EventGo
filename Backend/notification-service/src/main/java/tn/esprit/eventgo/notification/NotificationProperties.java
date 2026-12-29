package tn.esprit.eventgo.notification;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("eventgo.notification")
public record NotificationProperties(
        String from,
        List<String> topics,
        Duration pollInterval,
        int maxAttempts,
        Duration firstRetryDelay,
        Duration lease) {
}
