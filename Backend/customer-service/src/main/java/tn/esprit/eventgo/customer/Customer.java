package tn.esprit.eventgo.customer;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.List;
import lombok.Builder;
import lombok.Getter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Profil métier. L'identité (mot de passe, email) appartient à Keycloak ; l'id est celui du compte. */
@Getter
@Builder(toBuilder = true)
@Document("customers")
public class Customer {

    public record Preferences(String city, List<String> categories) {
    }

    @Id
    private String id;
    private String name;
    private String email;
    private String phone;
    private Preferences preferences;
    private CustomerStatus status;
    private Instant createdAt;
    /** Faux tant que RabbitMQ n'a pas accepté l'événement de bienvenue. */
    @JsonIgnore
    private boolean welcomed;
}
