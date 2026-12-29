package tn.esprit.eventgo.payment;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRepository extends JpaRepository<Payment, String> {

    Optional<Payment> findByReservationId(String reservationId);

    @Query("select p.id from Payment p where p.status = INITIATED and p.expiresAt < :now")
    List<String> findExpiredIds(Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findForUpdate(String id);
}
