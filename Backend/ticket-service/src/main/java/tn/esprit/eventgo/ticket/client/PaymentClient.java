package tn.esprit.eventgo.ticket.client;

import java.math.BigDecimal;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.eventgo.ticket.messaging.DomainEvent;

@FeignClient(name = "payment-service", configuration = ServiceToken.class)
public interface PaymentClient {

    record PaymentRequest(String reservationId, BigDecimal amount, String currency, DomainEvent.Recipient customer) {
    }

    record PaymentView(String id) {
    }

    @PostMapping("/api/payments")
    PaymentView start(@RequestBody PaymentRequest request);
}
