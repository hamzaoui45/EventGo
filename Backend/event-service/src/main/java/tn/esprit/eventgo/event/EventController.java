package tn.esprit.eventgo.event;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService events;

    public record HoldRequest(@Min(1) int quantity) {
    }

    @GetMapping
    public List<Event> catalogue() {
        return events.catalogue();
    }

    /** Tous les événements de l'organisateur connecté, brouillons compris. */
    @GetMapping("/mine")
    public List<Event> mine(Principal user) {
        return events.ownedBy(user.getName());
    }

    @GetMapping("/{id}")
    public Event get(@PathVariable Long id, Principal user) {
        return events.get(id, user == null ? null : user.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Event create(@Valid @RequestBody EventRequest request, Principal user) {
        return events.create(request, user.getName());
    }

    @PutMapping("/{id}")
    public Event update(@PathVariable Long id, @Valid @RequestBody EventRequest request,
                        Principal user) {
        return events.update(id, request, user.getName());
    }

    @PatchMapping("/{id}/publish")
    public Event publish(@PathVariable Long id, Principal user) {
        return events.publish(id, user.getName());
    }

    /** Appelé par ticket-service. */
    @PutMapping("/{id}/holds/{reservationId}")
    public Event hold(@PathVariable Long id, @PathVariable String reservationId,
                      @Valid @RequestBody HoldRequest request) {
        return events.hold(id, reservationId, request.quantity());
    }

    /** Appelé par ticket-service. */
    @DeleteMapping("/{id}/holds/{reservationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable Long id, @PathVariable String reservationId) {
        events.release(id, reservationId);
    }
}
