package tn.esprit.eventgo.event;

import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/** Données de démonstration, seulement si la base est vide. L'organisateur 1 est créé par organizer-service. */
@Component
@ConditionalOnBooleanProperty("eventgo.demo-data")
@RequiredArgsConstructor
class DemoData implements ApplicationRunner {

    private static final String SAMI = "5a111111-0000-4000-8000-000000000001";

    private final EventRepository events;

    @Override
    public void run(ApplicationArguments args) {
        if (events.count() > 0) {
            return;
        }
        add("Nuit du malouf", "Musique", "Palais Ennejma Ezzahra, Sidi Bou Saïd", 9, 20, "40", 120,
                "Un orchestre de douze musiciens reprend les grandes noubas, du coucher du soleil à minuit.");
        add("Jazz à Carthage", "Musique", "Théâtre romain, Carthage", 21, 21, "65", 400,
                "Trois formations sur la même scène, de Tunis, de Naples et de La Nouvelle-Orléans.");
        add("Le Bourgeois en dialecte", "Théâtre", "Théâtre municipal, Tunis", 14, 19, "25", 300,
                "Molière joué en tunisien, avec une troupe de jeunes comédiens de l'ISAD.");
        add("Courts d'ici", "Cinéma", "Cinéma Le Rio, Tunis", 5, 18, "12", 90,
                "Sept courts métrages tunisiens, suivis d'une rencontre avec les réalisatrices.");
        add("Derby de handball", "Sport", "Salle El Menzah, Tunis", 12, 17, "15", 800,
                "Le grand derby de la capitale. Ouverture des portes une heure avant le match.");
        add("Semi-marathon des oasis", "Sport", "Place de l'Indépendance, Tozeur", 47, 8, "30", 500,
                "21 km entre palmeraie et désert. Dossard, ravitaillement et médaille compris.");
        add("Coder un jeu en un week-end", "Atelier", "The Dot, Tunis", 26, 9, "0", 40,
                "Deux jours en équipe, de l'idée au jeu jouable. Débutants bienvenus, ordinateur nécessaire.");
        add("Festival des saveurs", "Festival", "Port de Houmt Souk, Djerba", 60, 11, "20", 4,
                "Trente cuisinières et cuisiniers, un seul port.");
    }

    private void add(String title, String category, String location, int inDays, int hour, String price, int capacity,
                     String description) {
        var event = new Event(new EventRequest(title, description, category, location,
                LocalDate.now().plusDays(inDays).atTime(hour, 0), new BigDecimal(price), capacity),
                new OrganizerClient.OrganizerView(1L, "Sami Productions", "APPROVED"), SAMI);
        event.publish();
        events.save(event);
    }
}
