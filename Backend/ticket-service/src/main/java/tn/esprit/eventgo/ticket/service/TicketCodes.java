package tn.esprit.eventgo.ticket.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Code signé avec une clé secrète : impossible à deviner, et identique si la confirmation
 * est rejouée (l'email et la base donnent toujours le même code).
 */
@Component
public class TicketCodes {

    private final SecretKeySpec key;

    public TicketCodes(@Value("${eventgo.ticket-secret}") String secret) {
        key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String codeFor(String reservationId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            byte[] signature = mac.doFinal(reservationId.getBytes(StandardCharsets.UTF_8));
            return "EVG-" + HexFormat.of().withUpperCase().formatHex(signature, 0, 8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
