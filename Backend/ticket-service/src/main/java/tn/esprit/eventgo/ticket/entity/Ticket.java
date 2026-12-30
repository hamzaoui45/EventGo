package tn.esprit.eventgo.ticket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Un billet par réservation, valable pour toutes ses places. Émis après le paiement. */
@Entity
@Table(name = "tickets")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ticket {

    @Id
    private String id;
    @Column(unique = true, nullable = false)
    private String reservationId;
    /** Texte à encoder dans le QR code. */
    private String qrCode;
    private int seats;
    private Instant issuedAt = Instant.now();

    public Ticket(Reservation r, String qrCode) {
        id = r.getId();
        reservationId = r.getId();
        seats = r.getQuantity();
        this.qrCode = qrCode;
    }
}
