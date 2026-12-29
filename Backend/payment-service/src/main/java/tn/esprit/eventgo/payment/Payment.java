package tn.esprit.eventgo.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Aucune donnée de carte n'est reçue ni stockée. */
@Entity
@Table(name = "payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {

    @Id
    private String id;
    @Column(unique = true, nullable = false)
    private String reservationId;
    @Column(precision = 12, scale = 3)
    private BigDecimal amount;
    private String currency;
    @Enumerated(EnumType.STRING)
    private PaymentStatus status = PaymentStatus.INITIATED;
    private String transactionRef;
    private Instant createdAt = Instant.now();
    /** Sans paiement avant cette heure, la réservation est annulée. */
    private Instant expiresAt;

    private String customerId;
    private String customerName;
    private String customerEmail;

    Payment(PaymentRequest r, Duration timeout) {
        expiresAt = createdAt.plus(timeout);
        id = UUID.randomUUID().toString();
        transactionRef = "TX-" + id.substring(0, 8).toUpperCase();
        reservationId = r.reservationId();
        amount = r.amount();
        currency = r.currency();
        customerId = r.customer().customerId();
        customerName = r.customer().name();
        customerEmail = r.customer().email();
    }

    void finish(PaymentStatus result) {
        status = result;
    }
}
