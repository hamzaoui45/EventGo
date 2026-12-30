package tn.esprit.eventgo.ticket.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "customer-service", configuration = UserTokenRelay.class)
public interface CustomerClient {

    record CustomerView(String id, String name, String email, String status) {
    }

    @GetMapping("/api/customers/{id}")
    CustomerView get(@PathVariable("id") String id);
}
