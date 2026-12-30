package tn.esprit.eventgo.notification;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("eventgo.notification")
public record NotificationProperties(
        String from,
        Duration pollInterval,
        int maxAttempts,
        Duration firstRetryDelay,
        Duration lease) {
}
