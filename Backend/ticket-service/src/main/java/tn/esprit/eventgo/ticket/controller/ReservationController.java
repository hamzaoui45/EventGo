package tn.esprit.eventgo.ticket.controller;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.eventgo.ticket.dto.ReservationRequest;
import tn.esprit.eventgo.ticket.entity.Reservation;
import tn.esprit.eventgo.ticket.entity.Ticket;
import tn.esprit.eventgo.ticket.repository.ReservationRepository;
import tn.esprit.eventgo.ticket.service.ReservationService;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService service;

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public Reservation reserve(@Valid @RequestBody ReservationRequest request, Principal user) {
        return service.reserve(request, user.getName());
    }

    @GetMapping("/reservations/{id}")
    public Reservation reservation(@PathVariable String id, Principal user) {
        return service.get(id, user.getName());
    }

    /** Historique d'un client, pour lui-même ou pour un ADMIN. */
    @GetMapping("/reservations")
    public List<Reservation> history(@RequestParam String customerId, Authentication user) {
        boolean admin = user.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (!admin && !user.getName().equals(customerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return service.history(customerId);
    }

    /** Ventes confirmées, réservé à organizer-service. */
    @GetMapping("/reservations/stats")
    public List<ReservationRepository.Sales> stats(@RequestParam List<Long> eventId) {
        return service.sales(eventId);
    }

    /** Le billet porte le même id que sa réservation. 404 tant qu'elle n'est pas payée. */
    @GetMapping("/tickets/{id}")
    public Ticket ticket(@PathVariable String id, Principal user) {
        return service.ticket(id, user.getName());
    }
}
