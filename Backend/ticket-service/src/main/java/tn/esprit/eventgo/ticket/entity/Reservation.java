package tn.esprit.eventgo.ticket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tn.esprit.eventgo.ticket.client.CustomerClient;
import tn.esprit.eventgo.ticket.client.EventClient;

/** Garde une copie du titre, de la date et du prix : ce que le client a réellement acheté. */
@Entity
@Table(name = "reservations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation {

    @Id
    private String id;
    private String customerId;
    private String customerName;
    private String customerEmail;
    private Long eventId;
    private String eventTitle;
    private LocalDateTime eventDate;
    private String location;
    private int quantity;
    @Column(precision = 12, scale = 3)
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private ReservationStatus status = ReservationStatus.PENDING;
    /** Vide tant que payment-service n'a pas répondu. */
    private String paymentId;
    private Instant createdAt = Instant.now();

    public Reservation(String id, int quantity, CustomerClient.CustomerView customer,
                       EventClient.EventView event) {
        this.id = id;
        customerId = customer.id();
        customerName = customer.name();
        customerEmail = customer.email();
        eventId = event.id();
        eventTitle = event.title();
        eventDate = event.dateTime();
        location = event.location();
        this.quantity = quantity;
        amount = event.price().multiply(BigDecimal.valueOf(quantity));
    }

    public void confirm() {
        status = ReservationStatus.CONFIRMED;
    }

    public void cancel() {
        status = ReservationStatus.CANCELLED;
    }
}
