package tn.esprit.eventgo.organizer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class OrganizerService {

    static final String ROUTING_KEY = "organizer-events";

    public record EventSales(Long eventId, String title, int capacity, long seatsSold, BigDecimal revenue) {
    }

    private final OrganizerRepository organizers;
    private final EventClient events;
    private final TicketClient tickets;
    private final EventPublisher publisher;

    public List<Organizer> all() {
        return organizers.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    public Organizer get(Long id) {
        return organizers.findById(id).orElseThrow(OrganizerService::notFound);
    }

    public Organizer ofUser(String userId) {
        return organizers.findByUserId(userId).orElseThrow(OrganizerService::notFound);
    }

    @Transactional
    public Organizer create(String userId, String email, OrganizerRequest request) {
        if (organizers.findByUserId(userId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vous avez déjà un profil organisateur");
        }
        return organizers.save(new Organizer(userId, email, request));
    }

    @Transactional
    public Organizer update(Long id, String userId, OrganizerRequest request) {
        Organizer organizer = owned(id, userId);
        organizer.update(request);
        return organizer;
    }

    @Transactional
    public Organizer approve(Long id) {
        Organizer o = get(id);
        boolean first = o.getStatus() == OrganizerStatus.PENDING;
        o.setStatus(OrganizerStatus.APPROVED);
        if (first) {
            String key = "organizer-" + o.getId();
            publisher.publish(ROUTING_KEY, new DomainEvent("OrganizerApproved-" + o.getUserId(), "OrganizerApproved", Instant.now(),
                    key, new DomainEvent.Recipient(o.getUserId(), o.getDisplayName(), o.getEmail()),
                    Map.of("organizerId", o.getId())));
        }
        return o;
    }

    @Transactional
    public Organizer suspend(Long id) {
        Organizer o = get(id);
        o.setStatus(OrganizerStatus.SUSPENDED);
        return o;
    }

    /** Le propriétaire voit aussi ses brouillons. */
    public List<EventClient.EventView> events(Long id, String userId) {
        Organizer o = get(id);
        return o.getUserId().equals(userId)
                ? call(events::mine)
                : call(events::catalogue).stream().filter(e -> id.equals(e.organizerId())).toList();
    }

    public List<EventSales> stats(Long id, String userId) {
        owned(id, userId);
        var mine = call(events::mine);
        if (mine.isEmpty()) {
            return List.of();
        }
        var sales = call(() -> tickets.sales(mine.stream().map(EventClient.EventView::id).toList())).stream()
                .collect(Collectors.toMap(TicketClient.Sales::eventId, Function.identity()));
        return mine.stream().map(e -> {
            var s = sales.getOrDefault(e.id(), new TicketClient.Sales(e.id(), 0, BigDecimal.ZERO));
            return new EventSales(e.id(), e.title(), e.capacity(), s.seatsSold(), s.revenue());
        }).toList();
    }

    private Organizer owned(Long id, String userId) {
        return organizers.findById(id).filter(o -> o.getUserId().equals(userId)).orElseThrow(OrganizerService::notFound);
    }

    private static <T> T call(Supplier<T> remote) {
        try {
            return remote.get();
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Événements ou ventes indisponibles pour le moment", e);
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Organisateur introuvable");
    }
}
