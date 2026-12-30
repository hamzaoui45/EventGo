package tn.esprit.eventgo.ticket.messaging;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.eventgo.ticket.client.EventClient;
import tn.esprit.eventgo.ticket.config.RabbitConfig;
import tn.esprit.eventgo.ticket.entity.Reservation;
import tn.esprit.eventgo.ticket.entity.ReservationStatus;
import tn.esprit.eventgo.ticket.entity.Ticket;
import tn.esprit.eventgo.ticket.repository.ReservationRepository;
import tn.esprit.eventgo.ticket.repository.TicketRepository;
import tn.esprit.eventgo.ticket.service.TicketCodes;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Étapes 6 et 7 : le résultat du paiement confirme ou annule la réservation.
 * Message invalide : journalisé et sauté.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentResultListener {

    public static final String TOPIC = "reservation-events";
    private static final Set<String> HANDLED = Set.of("PaymentSucceeded", "PaymentFailed", "PaymentExpired");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final JsonMapper json;
    private final ReservationRepository reservations;
    private final TicketRepository tickets;
    private final TicketCodes codes;
    private final EventClient events;
    private final EventPublisher publisher;

    @RabbitListener(queues = RabbitConfig.PAYMENT_QUEUE)
    @Transactional
    public void onPayment(String message) {
        DomainEvent event = read(message);
        if (!HANDLED.contains(event.type())) {
            return;
        }
        if (event.data() == null || !(event.data().get("reservationId") instanceof String reservationId)) {
            throw new AmqpRejectAndDontRequeueException("reservationId manquant");
        }
        var found = reservations.findForUpdate(reservationId);
        if (found.isEmpty() || found.get().getStatus() != ReservationStatus.PENDING) {
            log.info("{} ignoré pour {} : inconnue ou déjà traitée", event.type(), reservationId);
            return;
        }
        if (event.type().equals("PaymentSucceeded")) {
            confirm(found.get(), event.correlationId());
        } else {
            cancel(found.get());
        }
    }

    private void confirm(Reservation r, String correlationId) {
        r.confirm();
        Ticket ticket = tickets.save(new Ticket(r, codes.codeFor(r.getId())));
        publisher.publish(TOPIC, new DomainEvent("ReservationConfirmed-" + r.getId(), "ReservationConfirmed",
                Instant.now(), correlationId,
                new DomainEvent.Recipient(r.getCustomerId(), r.getCustomerName(), r.getCustomerEmail()),
                Map.of("reservationId", r.getId(),
                        "eventTitle", r.getEventTitle(),
                        "eventDate", r.getEventDate().format(DATE),
                        "location", r.getLocation(),
                        "quantity", r.getQuantity(),
                        "ticketCode", ticket.getQrCode())));
        log.info("Réservation {} confirmée", r.getId());
    }

    private void cancel(Reservation r) {
        events.release(r.getEventId(), r.getId());
        r.cancel();
        log.info("Réservation {} annulée, places libérées", r.getId());
    }

    private DomainEvent read(String message) {
        try {
            DomainEvent event = json.readValue(message, DomainEvent.class);
            if (event != null && event.type() != null) {
                return event;
            }
        } catch (JacksonException e) {
            log.warn("Message illisible sur payment-events : {}", e.getOriginalMessage());
        }
        throw new AmqpRejectAndDontRequeueException("Événement invalide");
    }
}
