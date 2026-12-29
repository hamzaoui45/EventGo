package tn.esprit.eventgo.organizer;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/** Données de démonstration, seulement si la base est vide. Le compte "sami" vient de Infra/keycloak/eventgo-realm.json. */
@Component
@ConditionalOnBooleanProperty("eventgo.demo-data")
@RequiredArgsConstructor
class DemoData implements ApplicationRunner {

    private final OrganizerRepository organizers;

    @Override
    public void run(ApplicationArguments args) {
        if (organizers.count() == 0) {
            var sami = new Organizer("5a111111-0000-4000-8000-000000000001", "sami@example.com",
                    new OrganizerRequest("Sami Productions", "Concerts, théâtre et festivals dans toute la Tunisie."));
            sami.setStatus(OrganizerStatus.APPROVED);
            organizers.save(sami);
        }
    }
}
