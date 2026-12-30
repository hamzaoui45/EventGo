package tn.esprit.eventgo.ticket.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Le client n'est pas dans la requête : c'est la personne connectée. */
public record ReservationRequest(@NotNull Long eventId, @Min(1) @Max(10) int quantity) {
}
