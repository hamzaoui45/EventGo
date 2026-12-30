package tn.esprit.eventgo.organizer;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizerRepository extends JpaRepository<Organizer, Long> {

    Optional<Organizer> findByUserId(String userId);
}
