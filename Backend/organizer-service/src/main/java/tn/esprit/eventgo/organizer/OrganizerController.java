package tn.esprit.eventgo.organizer;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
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
@RequestMapping("/api/organizers")
@RequiredArgsConstructor
public class OrganizerController {

    /** Ce que tout le monde peut voir : ni email, ni compte. */
    public record PublicProfile(Long id, String displayName, String description, OrganizerStatus status) {
    }

    private final OrganizerService organizers;

    /** ADMIN. */
    @GetMapping
    public List<Organizer> all() {
        return organizers.all();
    }

    @GetMapping("/me")
    public Organizer me(Principal user) {
        return organizers.ofUser(user.getName());
    }

    @GetMapping("/{id}")
    public PublicProfile get(@PathVariable Long id) {
        Organizer o = organizers.get(id);
        return new PublicProfile(o.getId(), o.getDisplayName(), o.getDescription(), o.getStatus());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Organizer create(@Valid @RequestBody OrganizerRequest request, @AuthenticationPrincipal Jwt user) {
        return organizers.create(user.getSubject(), user.getClaimAsString("email"), request);
    }

    @PutMapping("/{id}")
    public Organizer update(@PathVariable Long id, @Valid @RequestBody OrganizerRequest request, Principal user) {
        return organizers.update(id, user.getName(), request);
    }

    @GetMapping("/{id}/events")
    public List<EventClient.EventView> events(@PathVariable Long id, Principal user) {
        return organizers.events(id, user.getName());
    }

    @GetMapping("/{id}/stats")
    public List<OrganizerService.EventSales> stats(@PathVariable Long id, Principal user) {
        return organizers.stats(id, user.getName());
    }

    /** ADMIN. */
    @PatchMapping("/{id}/approve")
    public Organizer approve(@PathVariable Long id) {
        return organizers.approve(id);
    }

    /** ADMIN. */
    @PatchMapping("/{id}/suspend")
    public Organizer suspend(@PathVariable Long id) {
        return organizers.suspend(id);
    }

    @ExceptionHandler(EventPublisher.PublishException.class)
    public ProblemDetail rabbitDown() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Validation non enregistrée, réessayez dans un instant");
    }
}
