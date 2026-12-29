package tn.esprit.eventgo.event;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Entity
@Table(name = "events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long organizerId;
    private String organizerName;
    /** Compte Keycloak propriétaire : seul lui peut modifier l'événement. */
    @JsonIgnore
    private String ownerId;
    private String title;
    @Column(length = 2000)
    private String description;
    private String category;
    private String location;
    private LocalDateTime dateTime;
    @Column(precision = 12, scale = 3)
    private BigDecimal price;
    private int capacity;
    private int seatsLeft;
    @Enumerated(EnumType.STRING)
    private EventStatus status = EventStatus.DRAFT;

    Event(EventRequest r, OrganizerClient.OrganizerView organizer, String ownerId) {
        organizerId = organizer.id();
        organizerName = organizer.displayName();
        this.ownerId = ownerId;
        update(r);
    }

    void update(EventRequest r) {
        int held = capacity - seatsLeft;
        if (r.capacity() < held) {
            throw conflict(held + " places sont déjà réservées");
        }
        title = r.title();
        description = r.description();
        category = r.category();
        location = r.location();
        dateTime = r.dateTime();
        price = r.price();
        capacity = r.capacity();
        setSeatsLeft(capacity - held);
    }

    void publish() {
        if (status != EventStatus.DRAFT) {
            throw conflict("Seul un brouillon peut être publié");
        }
        if (!dateTime.isAfter(LocalDateTime.now())) {
            throw conflict("La date de l'événement est passée");
        }
        status = EventStatus.PUBLISHED;
    }

    void hold(int quantity) {
        if (status != EventStatus.PUBLISHED || !dateTime.isAfter(LocalDateTime.now())) {
            throw conflict("Cet événement n'est pas ouvert à la réservation");
        }
        if (seatsLeft < quantity) {
            throw conflict("Il reste " + seatsLeft + " place(s)");
        }
        setSeatsLeft(seatsLeft - quantity);
    }

    void release(int quantity) {
        setSeatsLeft(seatsLeft + quantity);
    }

    private void setSeatsLeft(int seats) {
        seatsLeft = seats;
        if (status == EventStatus.PUBLISHED && seats == 0) {
            status = EventStatus.SOLD_OUT;
        } else if (status == EventStatus.SOLD_OUT && seats > 0) {
            status = EventStatus.PUBLISHED;
        }
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
