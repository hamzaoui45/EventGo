package tn.esprit.eventgo.organizer;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "ticket-service", configuration = ServiceToken.class)
public interface TicketClient {

    record Sales(Long eventId, long seatsSold, BigDecimal revenue) {
    }

    @GetMapping("/api/reservations/stats")
    List<Sales> sales(@RequestParam("eventId") List<Long> eventIds);
}
