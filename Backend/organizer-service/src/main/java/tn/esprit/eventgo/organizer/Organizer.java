package tn.esprit.eventgo.organizer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "organizers")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Organizer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** Compte Keycloak : un profil organisateur par compte. */
    @Column(unique = true, nullable = false)
    private String userId;
    private String displayName;
    @Column(length = 1000)
    private String description;
    private String email;
    @Enumerated(EnumType.STRING)
    private OrganizerStatus status = OrganizerStatus.PENDING;
    private Instant createdAt = Instant.now();

    Organizer(String userId, String email, OrganizerRequest request) {
        this.userId = userId;
        this.email = email;
        update(request);
    }

    void update(OrganizerRequest request) {
        displayName = request.displayName();
        description = request.description();
    }

    void setStatus(OrganizerStatus status) {
        this.status = status;
    }
}
