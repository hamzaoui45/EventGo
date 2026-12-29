package tn.esprit.eventgo.customer;

import java.util.List;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "ticket-service", configuration = UserTokenRelay.class)
public interface TicketClient {

    /** Renvoyé tel quel : customer-service n'a pas à connaître le détail d'une réservation. */
    @GetMapping("/api/reservations")
    List<Map<String, Object>> reservationsOf(@RequestParam("customerId") String customerId);
}
