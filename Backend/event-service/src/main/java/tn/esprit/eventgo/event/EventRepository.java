package tn.esprit.eventgo.event;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface EventRepository extends JpaRepository<Event, Long> {

    List<Event> findByStatusInAndDateTimeAfterOrderByDateTime(List<EventStatus> statuses, LocalDateTime date);

    List<Event> findByOwnerIdOrderByDateTime(String ownerId);

    /** Verrouille la ligne : deux réservations simultanées ne peuvent pas vendre la même place. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id")
    Optional<Event> findForUpdate(Long id);
}
