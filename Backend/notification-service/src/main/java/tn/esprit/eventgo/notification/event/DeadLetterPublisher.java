package tn.esprit.eventgo.notification.event;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/** Met un message invalide de côté dans "topic-dlq", avec la raison dans l'en-tête x-exception-message. */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeadLetterPublisher {

    private final RabbitTemplate rabbit;

    /** Attend la confirmation : en cas d'échec, l'exception laisse le message dans sa file d'origine. */
    public void setAside(String topic, String message, String reason) {
        String queue = topic + RabbitConfig.DEAD_LETTER_SUFFIX;
        var correlation = new CorrelationData();
        rabbit.convertAndSend("", queue, message, m -> {
            m.getMessageProperties().setHeader("x-exception-message", reason);
            return m;
        }, correlation);
        try {
            var confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
            if (!confirm.ack() || correlation.getReturned() != null) {
                throw new IllegalStateException("Message refusé par " + queue);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Pas de confirmation de " + queue, e);
        }
        log.warn("Message mis de côté dans {} : {}", queue, reason);
    }
}
