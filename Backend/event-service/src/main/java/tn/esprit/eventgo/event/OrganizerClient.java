package tn.esprit.eventgo.event;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = "organizer-service", configuration = UserTokenRelay.class)
public interface OrganizerClient {

    record OrganizerView(Long id, String displayName, String status) {
    }

    @GetMapping("/api/organizers/me")
    OrganizerView me();
}
