package tn.esprit.eventgo.payment;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Une réservation jamais payée ne garde pas ses places : son paiement expire et ticket-service les libère. */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentExpiry {

    private final PaymentRepository payments;
    private final PaymentService service;

    @Scheduled(fixedDelayString = "${eventgo.expiry-check-interval}")
    void expireOverdue() {
        for (String id : payments.findExpiredIds(Instant.now())) {
            try {
                service.expire(id);
                log.info("Paiement {} expiré", id);
            } catch (EventPublisher.PublishException e) {
                log.warn("RabbitMQ arrêté, les paiements expirés seront traités plus tard");
                return;
            }
        }
    }
}
