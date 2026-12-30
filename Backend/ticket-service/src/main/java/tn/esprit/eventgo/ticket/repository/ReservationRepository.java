package tn.esprit.eventgo.ticket.repository;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.eventgo.ticket.entity.Reservation;
import tn.esprit.eventgo.ticket.entity.ReservationStatus;

public interface ReservationRepository extends JpaRepository<Reservation, String> {

    List<Reservation> findTop50ByStatusAndPaymentIdIsNullOrderByCreatedAt(ReservationStatus status);

    List<Reservation> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    record Sales(Long eventId, long seatsSold, BigDecimal revenue) {
    }

    @Query("select new tn.esprit.eventgo.ticket.repository.ReservationRepository$Sales(r.eventId, sum(r.quantity), sum(r.amount)) "
            + "from Reservation r where r.status = CONFIRMED and r.eventId in :eventIds group by r.eventId")
    List<Sales> sales(List<Long> eventIds);

    /** Ne touche que cette colonne : le paiement peut être confirmé pendant ce temps. */
    @Transactional
    @Modifying
    @Query("update Reservation r set r.paymentId = :paymentId where r.id = :id")
    void savePaymentId(String id, String paymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    Optional<Reservation> findForUpdate(String id);
}
