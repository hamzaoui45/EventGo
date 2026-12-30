package tn.esprit.eventgo.payment;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentService {

    static final String ROUTING_KEY = "payment-events";

    private final PaymentRepository payments;
    private final EventPublisher publisher;
    private final Duration timeout;

    public PaymentService(PaymentRepository payments, EventPublisher publisher,
                          @Value("${eventgo.payment-timeout}") Duration timeout) {
        this.payments = payments;
        this.publisher = publisher;
        this.timeout = timeout;
    }

    /** Rejouable : une réservation n'a qu'un paiement, le même est renvoyé. */
    @Transactional
    public Payment start(PaymentRequest request) {
        return payments.findByReservationId(request.reservationId())
                .orElseGet(() -> payments.saveAndFlush(new Payment(request, timeout)));
    }

    @Transactional(readOnly = true)
    public Payment get(String id, String customerId) {
        return payments.findById(id).filter(p -> p.getCustomerId().equals(customerId)).orElseThrow(PaymentService::notFound);
    }

    /** Réponse de la banque simulée, déclenchée par le client lui-même. */
    @Transactional
    public Payment finish(String id, PaymentStatus result, String customerId) {
        get(id, customerId);
        return finish(id, result);
    }

    /** Annule un paiement oublié, sauf s'il vient d'aboutir : la ligne est verrouillée. */
    @Transactional
    public void expire(String id) {
        if (payments.findForUpdate(id).orElseThrow(PaymentService::notFound).getStatus() == PaymentStatus.INITIATED) {
            finish(id, PaymentStatus.EXPIRED);
        }
    }

    private Payment finish(String id, PaymentStatus result) {
        Payment p = payments.findForUpdate(id).orElseThrow(PaymentService::notFound);
        if (p.getStatus() == result) {
            return p;
        }
        if (p.getStatus() != PaymentStatus.INITIATED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Paiement déjà terminé : " + p.getStatus());
        }
        if (result != PaymentStatus.EXPIRED && p.getExpiresAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le délai de paiement est dépassé");
        }
        p.finish(result);
        String type = switch (result) {
            case SUCCESS -> "PaymentSucceeded";
            case EXPIRED -> "PaymentExpired";
            default -> "PaymentFailed";
        };
        publisher.publish(ROUTING_KEY, new DomainEvent(type + "-" + p.getId(), type, Instant.now(), p.getReservationId(),
                new DomainEvent.Recipient(p.getCustomerId(), p.getCustomerName(), p.getCustomerEmail()),
                Map.of("paymentId", p.getId(),
                        "reservationId", p.getReservationId(),
                        "amount", p.getAmount().toPlainString(),
                        "currency", p.getCurrency(),
                        "transactionRef", p.getTransactionRef())));
        return p;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Paiement introuvable");
    }
}
