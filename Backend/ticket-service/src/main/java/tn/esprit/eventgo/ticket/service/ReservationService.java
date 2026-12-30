package tn.esprit.eventgo.ticket.service;

import feign.FeignException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.eventgo.ticket.client.CustomerClient;
import tn.esprit.eventgo.ticket.client.EventClient;
import tn.esprit.eventgo.ticket.client.PaymentClient;
import tn.esprit.eventgo.ticket.dto.ReservationRequest;
import tn.esprit.eventgo.ticket.entity.Reservation;
import tn.esprit.eventgo.ticket.entity.ReservationStatus;
import tn.esprit.eventgo.ticket.entity.Ticket;
import tn.esprit.eventgo.ticket.messaging.DomainEvent;
import tn.esprit.eventgo.ticket.repository.ReservationRepository;
import tn.esprit.eventgo.ticket.repository.TicketRepository;

/** Étapes 2 à 4 du parcours : vérifier le client, bloquer les places, créer la réservation, demander le paiement. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservations;
    private final TicketRepository tickets;
    private final EventClient events;
    private final PaymentClient payments;
    private final CustomerClient customers;

    public Reservation reserve(ReservationRequest request, String userId) {
        var customer = activeCustomer(userId);
        String id = UUID.randomUUID().toString();
        Reservation reservation;
        try {
            var event = events.hold(request.eventId(), id, new EventClient.HoldRequest(request.quantity()));
            reservation = reservations.save(new Reservation(id, request.quantity(), customer, event));
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Événement introuvable");
        } catch (FeignException.Conflict e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Événement complet ou fermé à la réservation");
        } catch (RuntimeException e) {
            // La réponse a pu se perdre après le blocage des places : on les libère.
            releaseQuietly(request.eventId(), id);
            log.warn("Réservation {} refusée : {}", id, e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Réservation impossible pour le moment");
        }
        return requestPayment(reservation);
    }

    /** La réservation d'un autre client est traitée comme inconnue. */
    public Reservation get(String id, String userId) {
        return reservations.findById(id).filter(r -> r.getCustomerId().equals(userId))
                .orElseThrow(ReservationService::notFound);
    }

    public Ticket ticket(String id, String userId) {
        get(id, userId);
        return tickets.findById(id).orElseThrow(ReservationService::notFound);
    }

    public List<Reservation> history(String customerId) {
        return reservations.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    public List<ReservationRepository.Sales> sales(List<Long> eventIds) {
        return reservations.sales(eventIds);
    }

    /** payment-service arrêté : la réservation reste PENDING et la demande est relancée ici. */
    @Scheduled(fixedDelayString = "${eventgo.payment-retry-interval}")
    void retryMissingPayments() {
        reservations.findTop50ByStatusAndPaymentIdIsNullOrderByCreatedAt(ReservationStatus.PENDING)
                .forEach(this::requestPayment);
    }

    private Reservation requestPayment(Reservation r) {
        String paymentId;
        try {
            paymentId = payments.start(new PaymentClient.PaymentRequest(r.getId(), r.getAmount(), "TND",
                    new DomainEvent.Recipient(r.getCustomerId(), r.getCustomerName(), r.getCustomerEmail()))).id();
        } catch (RuntimeException e) {
            log.warn("Paiement non demandé pour {}, nouvel essai plus tard : {}", r.getId(), e.getMessage());
            return r;
        }
        reservations.savePaymentId(r.getId(), paymentId);
        return reservations.findById(r.getId()).orElseThrow();
    }

    private CustomerClient.CustomerView activeCustomer(String userId) {
        CustomerClient.CustomerView customer;
        try {
            customer = customers.get(userId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Profil client introuvable, reconnectez-vous");
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Réservation impossible pour le moment");
        }
        if (!"ACTIVE".equals(customer.status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Votre compte ne permet pas de réserver");
        }
        return customer;
    }

    private void releaseQuietly(Long eventId, String reservationId) {
        try {
            events.release(eventId, reservationId);
        } catch (RuntimeException e) {
            log.error("Places de {} à libérer à la main sur l'événement {}", reservationId, eventId);
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
