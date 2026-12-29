package tn.esprit.eventgo.event;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Places bloquées pour une réservation de ticket-service. On ne connaît que son id. */
@Entity
@Table(name = "seat_holds")
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeatHold {

    @Id
    private String reservationId;
    private Long eventId;
    private int quantity;
}
