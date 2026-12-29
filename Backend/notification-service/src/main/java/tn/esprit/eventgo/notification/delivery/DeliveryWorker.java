package tn.esprit.eventgo.notification.delivery;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.eventgo.notification.NotificationProperties;

/**
 * Envoie les emails en attente. Un arrêt brutal entre l'envoi et markSent peut produire
 * un second email : on préfère un doublon rare à un billet jamais reçu.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryWorker {

    private final DeliveryQueue queue;
    private final JavaMailSender mailSender;
    private final NotificationProperties props;

    @Scheduled(fixedDelayString = "${eventgo.notification.poll-interval}")
    void deliverDue() {
        for (var next = queue.claimNext(); next.isPresent(); next = queue.claimNext()) {
            deliver(next.get());
        }
    }

    private void deliver(Notification n) {
        try {
            var mail = new SimpleMailMessage();
            mail.setFrom(props.from());
            mail.setTo(n.getEmail());
            mail.setSubject(n.getSubject());
            mail.setText(n.getBody());
            mailSender.send(mail);
        } catch (MailException e) {
            log.warn("Envoi {} échoué, essai {}/{} [correlationId={}] : {}",
                    n.getId(), n.getAttempts(), props.maxAttempts(), n.getCorrelationId(), e.getMessage());
            queue.markFailed(n, e.getMessage());
            return;
        }
        queue.markSent(n);
        log.info("{} envoyé [correlationId={}]", n.getType(), n.getCorrelationId());
    }
}
