package tn.esprit.eventgo.notification.template;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tn.esprit.eventgo.notification.event.DomainEvent;
import tn.esprit.eventgo.notification.event.InvalidEventException;

@Component
public class TemplateRenderer {

    private static final Pattern VARIABLE = Pattern.compile("\\{\\{(\\w+)}}");

    public record Rendered(String subject, String body) {
    }

    public Rendered render(Template template, DomainEvent event) {
        Map<String, Object> values = new HashMap<>();
        if (event.data() != null) {
            values.putAll(event.data());
        }
        values.put("name", event.recipient().name());
        // Un sujet tient sur une ligne : un retour chariot permettrait d'injecter des en-têtes.
        String subject = fill(template.subject(), values).replaceAll("[\\r\\n]+", " ");
        return new Rendered(subject, fill(template.body(), values));
    }

    private static String fill(String text, Map<String, Object> values) {
        return VARIABLE.matcher(text).replaceAll(m -> {
            Object value = values.get(m.group(1));
            if (value == null) {
                throw new InvalidEventException("Donnée manquante pour l'email : " + m.group(1));
            }
            return Matcher.quoteReplacement(value.toString());
        });
    }
}
