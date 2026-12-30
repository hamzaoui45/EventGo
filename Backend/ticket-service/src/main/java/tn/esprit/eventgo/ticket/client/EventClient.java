package tn.esprit.eventgo.ticket.client;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "event-service", configuration = ServiceToken.class)
public interface EventClient {

    record HoldRequest(int quantity) {
    }

    record EventView(Long id, String title, LocalDateTime dateTime, String location, BigDecimal price) {
    }

    @PutMapping("/api/events/{id}/holds/{reservationId}")
    EventView hold(@PathVariable("id") Long id, @PathVariable("reservationId") String reservationId,
                   @RequestBody HoldRequest request);

    @DeleteMapping("/api/events/{id}/holds/{reservationId}")
    void release(@PathVariable("id") Long id, @PathVariable("reservationId") String reservationId);
}
