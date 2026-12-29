package tn.esprit.eventgo.event;

import feign.FeignException;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
@RequiredArgsConstructor
public class EventService {

    private final EventRepository events;
    private final SeatHoldRepository holds;
    private final OrganizerClient organizers;

    @Transactional(readOnly = true)
    public List<Event> catalogue() {
        return events.findByStatusInAndDateTimeAfterOrderByDateTime(
                List.of(EventStatus.PUBLISHED, EventStatus.SOLD_OUT), LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public List<Event> ownedBy(String userId) {
        return events.findByOwnerIdOrderByDateTime(userId);
    }

    /** Un brouillon n'est visible que par son propriétaire. */
    @Transactional(readOnly = true)
    public Event get(Long id, String userId) {
        return events.findById(id)
                .filter(e -> e.getStatus() != EventStatus.DRAFT || e.getOwnerId().equals(userId))
                .orElseThrow(EventService::notFound);
    }

    public Event create(EventRequest request, String userId) {
        return events.save(new Event(request, approvedOrganizer(), userId));
    }

    public Event update(Long id, EventRequest request, String userId) {
        Event event = lockOwned(id, userId);
        event.update(request);
        return event;
    }

    public Event publish(Long id, String userId) {
        approvedOrganizer();
        Event event = lockOwned(id, userId);
        event.publish();
        return event;
    }

    /** Rejouable : la même réservation ne bloque ses places qu'une fois. */
    public Event hold(Long eventId, String reservationId, int quantity) {
        Event event = lock(eventId);
        if (!holds.existsById(reservationId)) {
            event.hold(quantity);
            holds.save(new SeatHold(reservationId, eventId, quantity));
        }
        return event;
    }

    /** Rejouable : libérer deux fois ne rend pas deux fois les places. */
    public void release(Long eventId, String reservationId) {
        Event event = lock(eventId);
        holds.findById(reservationId).filter(h -> h.getEventId().equals(eventId)).ifPresent(hold -> {
            event.release(hold.getQuantity());
            holds.delete(hold);
        });
    }

    private OrganizerClient.OrganizerView approvedOrganizer() {
        OrganizerClient.OrganizerView organizer;
        try {
            organizer = organizers.me();
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Créez d'abord votre profil organisateur");
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vérification de l'organisateur impossible pour le moment");
        }
        if (!"APPROVED".equals(organizer.status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Votre profil organisateur n'est pas validé");
        }
        return organizer;
    }

    private Event lockOwned(Long id, String userId) {
        Event event = lock(id);
        if (!event.getOwnerId().equals(userId)) {
            throw notFound();
        }
        return event;
    }

    private Event lock(Long id) {
        return events.findForUpdate(id).orElseThrow(EventService::notFound);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Événement introuvable");
    }
}
