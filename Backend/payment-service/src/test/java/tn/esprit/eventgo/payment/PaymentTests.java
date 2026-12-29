package tn.esprit.eventgo.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Kafka est remplacé ici ; l'échange réel est couvert par ticket-service et le test complet. */
@SpringBootTest(properties = {"spring.kafka.admin.auto-create=false", "eventgo.expiry-check-interval=1h"})
@AutoConfigureMockMvc
@Testcontainers
class PaymentTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired PaymentService service;
    @Autowired PaymentExpiry expiry;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @MockitoBean EventPublisher publisher;

    @Test
    void oneReservationHasOnePayment() {
        assertThat(service.start(request("r-1")).getId()).isEqualTo(service.start(request("r-1")).getId());
    }

    @Test
    void confirmPublishesOnceAndCannotBeReversed() throws Exception {
        String id = service.start(request("r-2")).getId();
        mvc.perform(patch("/api/payments/{id}/confirm", id).with(lina())).andExpect(status().isOk());
        mvc.perform(patch("/api/payments/{id}/confirm", id).with(lina())).andExpect(status().isOk());
        mvc.perform(patch("/api/payments/{id}/fail", id).with(lina())).andExpect(status().isConflict());

        var event = ArgumentCaptor.forClass(DomainEvent.class);
        verify(publisher, times(1)).publish(eq("payment-events"), event.capture());
        assertThat(event.getValue().type()).isEqualTo("PaymentSucceeded");
        assertThat(event.getValue().data()).containsEntry("reservationId", "r-2").containsEntry("amount", "90.000");
        assertThat(event.getValue().recipient().email()).isEqualTo("lina@example.com");
    }

    @Test
    void kafkaDownLeavesThePaymentUnchanged() throws Exception {
        String id = service.start(request("r-3")).getId();
        doThrow(new EventPublisher.PublishException(null)).when(publisher).publish(any(), any());

        mvc.perform(patch("/api/payments/{id}/confirm", id).with(lina())).andExpect(status().isServiceUnavailable());
        assertThat(service.get(id, "42").getStatus()).isEqualTo(PaymentStatus.INITIATED);
    }

    @Test
    void invalidPaymentIsRejected() throws Exception {
        mvc.perform(post("/api/payments").with(service()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reservationId\":\"r-4\",\"amount\":-1,\"currency\":\"TND\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void aPaymentIsOnlyForItsCustomerAndCreatedOnlyByServices() throws Exception {
        String id = service.start(request("r-5")).getId();
        var other = jwt().jwt(j -> j.subject("99"));
        mvc.perform(patch("/api/payments/{id}/confirm", id).with(other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/payments/{id}", id).with(other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/payments/{id}", id)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/payments").with(lina()).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
    }

    @Test
    void forgottenPaymentExpiresAndCanNoLongerBePaid() throws Exception {
        String late = service.start(request("r-6")).getId();
        String paid = service.start(request("r-7")).getId();
        String recent = service.start(request("r-8")).getId();
        service.finish(paid, PaymentStatus.SUCCESS, "42");
        jdbc.update("update payments set expires_at = now() - interval '1 minute' where id in (?, ?)", late, paid);

        mvc.perform(patch("/api/payments/{id}/confirm", late).with(lina())).andExpect(status().isConflict());
        expiry.expireOverdue();

        assertThat(service.get(late, "42").getStatus()).isEqualTo(PaymentStatus.EXPIRED);
        assertThat(service.get(paid, "42").getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(service.get(recent, "42").getStatus()).isEqualTo(PaymentStatus.INITIATED);
        verify(publisher, times(1)).publish(eq("payment-events"), argThat(e -> e.type().equals("PaymentExpired")));
    }

    private static RequestPostProcessor lina() {
        return jwt().jwt(j -> j.subject("42"));
    }

    private static RequestPostProcessor service() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_SERVICE"));
    }

    private static PaymentRequest request(String reservationId) {
        return new PaymentRequest(reservationId, new BigDecimal("90.000"), "TND",
                new PaymentRequest.Customer("42", "Lina", "lina@example.com"));
    }
}
