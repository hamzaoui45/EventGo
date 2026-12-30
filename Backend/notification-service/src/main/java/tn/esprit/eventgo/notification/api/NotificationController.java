package tn.esprit.eventgo.notification.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.eventgo.notification.delivery.DeliveryQueue;
import tn.esprit.eventgo.notification.delivery.DeliveryStatus;
import tn.esprit.eventgo.notification.delivery.Notification;
import tn.esprit.eventgo.notification.delivery.NotificationRepository;
import tn.esprit.eventgo.notification.delivery.NotificationService;
import tn.esprit.eventgo.notification.event.DomainEvent;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationRepository notifications;
    private final NotificationService service;
    private final DeliveryQueue queue;

    public record TestRequest(@NotBlank String name, @NotBlank @Email String email) {
    }

    /** Les 50 plus récentes d'abord. */
    @GetMapping
    public List<Notification> list(@RequestParam(required = false) DeliveryStatus status,
                                   @RequestParam(defaultValue = "0") int page) {
        var request = PageRequest.of(Math.max(page, 0), 50, Sort.by(Sort.Direction.DESC, "createdAt"));
        return (status == null ? notifications.findAll(request) : notifications.findByStatus(status, request))
                .getContent();
    }

    @GetMapping("/{id}")
    public Notification get(@PathVariable String id) {
        return notifications.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** Envoie un email de bienvenue, sans passer par RabbitMQ. */
    @PostMapping("/test")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> test(@Valid @RequestBody TestRequest request) {
        String eventId = UUID.randomUUID().toString();
        service.accept(new DomainEvent(eventId, "WelcomeCustomer", Instant.now(), eventId,
                new DomainEvent.Recipient(null, request.name(), request.email()), Map.of()));
        return Map.of("eventId", eventId);
    }

    @PostMapping("/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Notification retry(@PathVariable String id) {
        get(id);
        if (!queue.requeue(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        return get(id);
    }
}
