package tn.esprit.eventgo.ticket.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.eventgo.ticket.entity.Ticket;

public interface TicketRepository extends JpaRepository<Ticket, String> {
}
