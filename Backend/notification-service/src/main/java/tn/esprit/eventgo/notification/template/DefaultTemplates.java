package tn.esprit.eventgo.notification.template;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/** Ajoute les modèles manquants au démarrage, sans écraser ceux qui ont été modifiés. */
@Component
@RequiredArgsConstructor
public class DefaultTemplates implements ApplicationRunner {

    private static final List<Template> DEFAULTS = List.of(
            new Template("ReservationConfirmed", "Votre billet pour {{eventTitle}}", """
                    Bonjour {{name}},

                    Votre réservation est confirmée.

                    Événement : {{eventTitle}}
                    Date : {{eventDate}}
                    Lieu : {{location}}
                    Places : {{quantity}}
                    Code du billet : {{ticketCode}}

                    Présentez ce code à l'entrée.
                    L'équipe EventGo
                    """),
            new Template("PaymentSucceeded", "Paiement reçu : {{amount}} {{currency}}", """
                    Bonjour {{name}},

                    Nous avons bien reçu votre paiement de {{amount}} {{currency}}.
                    Référence : {{transactionRef}}

                    Votre billet arrive dans un second email.
                    L'équipe EventGo
                    """),
            new Template("PaymentFailed", "Votre paiement n'a pas abouti", """
                    Bonjour {{name}},

                    Le paiement de {{amount}} {{currency}} a été refusé.
                    Aucun billet n'a été émis. Vous pouvez refaire une réservation.
                    L'équipe EventGo
                    """),
            new Template("PaymentExpired", "Votre réservation a expiré", """
                    Bonjour {{name}},

                    Le paiement de {{amount}} {{currency}} n'a pas été fait à temps.
                    Vos places ont été remises en vente et rien n'a été débité.
                    L'équipe EventGo
                    """),
            new Template("WelcomeCustomer", "Bienvenue sur EventGo", """
                    Bonjour {{name}},

                    Votre compte est prêt. Bonne découverte !
                    L'équipe EventGo
                    """),
            new Template("OrganizerApproved", "Votre compte organisateur est validé", """
                    Bonjour {{name}},

                    Vous pouvez maintenant publier vos événements.
                    L'équipe EventGo
                    """));

    private final TemplateRepository templates;

    @Override
    public void run(ApplicationArguments args) {
        for (Template t : DEFAULTS) {
            try {
                templates.insert(t);
            } catch (DuplicateKeyException alreadyThere) {
                // on garde la version en base
            }
        }
    }
}
