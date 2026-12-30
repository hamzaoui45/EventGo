package tn.esprit.eventgo.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import feign.FeignException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import tn.esprit.eventgo.ticket.client.CustomerClient;
import tn.esprit.eventgo.ticket.client.EventClient;
import tn.esprit.eventgo.ticket.client.PaymentClient;
import tn.esprit.eventgo.ticket.dto.ReservationRequest;
import tn.esprit.eventgo.ticket.entity.Reservation;
import tn.esprit.eventgo.ticket.entity.ReservationStatus;
import tn.esprit.eventgo.ticket.repository.ReservationRepository;
import tn.esprit.eventgo.ticket.repository.TicketRepository;
import tn.esprit.eventgo.ticket.service.ReservationService;

/** Vrai RabbitMQ (Docker) ; event-service et payment-service sont remplacés. */
@SpringBootTest(properties = "eventgo.payment-retry-interval=300ms")
@AutoConfigureMockMvc
@Testcontainers
class ReservationTests {

    @Container
    @ServiceConnection
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:4.3-management-alpine");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    static final List<String> PUBLISHED = new CopyOnWriteArrayList<>();

    @TestConfiguration
    static class Spy {
        @RabbitListener(bindings = @QueueBinding(value = @Queue,
                exchange = @Exchange(name = "reservation-events", type = "fanout")))
        void on(String message) {
            PUBLISHED.add(message);
        }
    }

    @Autowired ReservationService service;
    @Autowired ReservationRepository reservations;
    @Autowired TicketRepository tickets;
    @Autowired RabbitTemplate rabbit;
    @MockitoBean EventClient events;
    @MockitoBean PaymentClient payments;
    @MockitoBean CustomerClient customers;
    @Autowired MockMvc mvc;

    @BeforeEach
    void otherServicesAreUp() {
        when(customers.get("42")).thenReturn(new CustomerClient.CustomerView("42", "Lina", "lina@example.com", "ACTIVE"));
        when(events.hold(any(), anyString(), any())).thenReturn(new EventClient.EventView(
                1L, "Jazz", LocalDateTime.of(2030, 1, 15, 20, 0), "Carthage", new BigDecimal("45.000")));
        when(payments.start(any())).thenAnswer(c -> new PaymentClient.PaymentView(UUID.randomUUID().toString()));
    }

    @Test
    void paidReservationIsConfirmedOnceEvenIfTheEventArrivesTwice() {
        Reservation r = service.reserve(request(), "42");
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.PENDING);
        assertThat(r.getPaymentId()).isNotNull();
        assertThat(r.getAmount()).isEqualByComparingTo("90");
        assertThat(tickets.findById(r.getId())).isEmpty();

        paymentResult("PaymentSucceeded", r.getId());
        paymentResult("PaymentSucceeded", r.getId());
        waitForStatus(r.getId(), ReservationStatus.CONFIRMED);

        String code = tickets.findById(r.getId()).orElseThrow().getQrCode();
        await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(10)).until(() ->
                PUBLISHED.stream().filter(m -> m.contains(r.getId()) && m.contains(code)).count() == 1);
    }

    @Test
    void failedPaymentCancelsAndReleasesSeatsEvenAfterAnOutage() {
        Reservation r = service.reserve(request(), "42");
        doThrow(mock(FeignException.class)).doNothing().when(events).release(1L, r.getId());

        paymentResult("PaymentFailed", r.getId());
        waitForStatus(r.getId(), ReservationStatus.CANCELLED);
        assertThat(tickets.findById(r.getId())).isEmpty();
    }

    @Test
    void paymentServiceDownKeepsPendingThenRetries() {
        doThrow(mock(FeignException.class)).when(payments).start(any());
        Reservation r = service.reserve(request(), "42");
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.PENDING);
        assertThat(r.getPaymentId()).isNull();

        otherServicesAreUpAgain();
        await().atMost(Duration.ofSeconds(10)).until(() ->
                reservations.findById(r.getId()).orElseThrow().getPaymentId() != null);
    }

    @Test
    void eventServiceDownOrFullRefusesTheReservation() {
        long before = reservations.count();
        when(events.hold(any(), anyString(), any())).thenThrow(mock(FeignException.Conflict.class));
        assertThatThrownBy(() -> service.reserve(request(), "42")).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("409");
        verify(events, never()).release(any(), any());

        doThrow(mock(FeignException.class)).when(events).hold(any(), anyString(), any());
        assertThatThrownBy(() -> service.reserve(request(), "42")).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("503");
        verify(events).release(eq(1L), anyString());
        assertThat(reservations.count()).isEqualTo(before);
    }

    @Test
    void unreadableMessageDoesNotBlockTheNext() {
        Reservation r = service.reserve(request(), "42");
        rabbit.convertAndSend("payment-events", "", "{cassé");
        paymentResult("PaymentSucceeded", r.getId());
        waitForStatus(r.getId(), ReservationStatus.CONFIRMED);
    }

    @Test
    void expiredPaymentCancelsAndReleasesSeats() {
        Reservation r = service.reserve(request(), "42");
        paymentResult("PaymentExpired", r.getId());
        waitForStatus(r.getId(), ReservationStatus.CANCELLED);
        verify(events).release(1L, r.getId());
    }

    @Test
    void blockedUnknownOrUncheckableCustomerCannotBook() {
        when(customers.get("42")).thenReturn(new CustomerClient.CustomerView("42", "Lina", "lina@example.com", "BLOCKED"));
        assertThatThrownBy(() -> service.reserve(request(), "42")).hasMessageContaining("403");
        when(customers.get("42")).thenThrow(new IllegalStateException("arrêté"));
        assertThatThrownBy(() -> service.reserve(request(), "42")).hasMessageContaining("503");
        verify(events, never()).hold(any(), any(), any());
    }

    @Test
    void reservationsArePrivateAndSalesAreForServices() throws Exception {
        Reservation r = service.reserve(new ReservationRequest(1L, 2), "42");
        paymentResult("PaymentSucceeded", r.getId());
        waitForStatus(r.getId(), ReservationStatus.CONFIRMED);

        var lina = jwt().jwt(j -> j.subject("42"));
        var other = jwt().jwt(j -> j.subject("99"));
        mvc.perform(get("/api/tickets/{id}", r.getId()).with(lina)).andExpect(status().isOk());
        mvc.perform(get("/api/tickets/{id}", r.getId()).with(other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/reservations/{id}", r.getId()).with(other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/reservations").param("customerId", "42").with(lina)).andExpect(status().isOk());
        mvc.perform(get("/api/reservations").param("customerId", "42").with(other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/reservations/stats").param("eventId", "1").with(lina)).andExpect(status().isForbidden());
        mvc.perform(get("/api/reservations/stats").param("eventId", "1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_SERVICE"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].eventId").value(1));
    }

    @Test
    void restCallsAreKeptInTheRestEventsQueue() throws Exception {
        mvc.perform(get("/api/reservations/inconnue").with(jwt().jwt(j -> j.subject("42")))).andExpect(status().isNotFound());
        await().atMost(Duration.ofSeconds(10)).until(() -> {
            Object message = rabbit.receiveAndConvert("rest-events");
            return message != null && message.toString().contains("/api/reservations/inconnue")
                    && message.toString().contains("404");
        });
    }

    private void otherServicesAreUpAgain() {
        org.mockito.Mockito.doReturn(new PaymentClient.PaymentView("p-1")).when(payments).start(any());
    }

    private void paymentResult(String type, String reservationId) {
        rabbit.convertAndSend("payment-events", type, """
                {"eventId":"%s-%s","type":"%s","correlationId":"%s","data":{"reservationId":"%s"}}
                """.formatted(type, reservationId, type, reservationId, reservationId));
    }

    private void waitForStatus(String id, ReservationStatus status) {
        await().atMost(Duration.ofSeconds(20)).until(() ->
                reservations.findById(id).orElseThrow().getStatus() == status);
    }

    private static ReservationRequest request() {
        return new ReservationRequest(1L, 2);
    }
}
