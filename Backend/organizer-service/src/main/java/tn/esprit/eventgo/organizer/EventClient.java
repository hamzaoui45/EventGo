package tn.esprit.eventgo.organizer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = "event-service", configuration = UserTokenRelay.class)
public interface EventClient {

    record EventView(Long id, Long organizerId, String title, String description, String category, String location,
                     LocalDateTime dateTime, BigDecimal price, int capacity, int seatsLeft, String status) {
    }

    @GetMapping("/api/events")
    List<EventView> catalogue();

    /** Brouillons compris. */
    @GetMapping("/api/events/mine")
    List<EventView> mine();
}
