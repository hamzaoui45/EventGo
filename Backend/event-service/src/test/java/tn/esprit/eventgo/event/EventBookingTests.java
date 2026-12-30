package tn.esprit.eventgo.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import feign.FeignException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class EventBookingTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired EventService service;
    @Autowired EventRepository events;
    @Autowired SeatHoldRepository holds;
    @Autowired MockMvc mvc;
    @MockitoBean OrganizerClient organizers;
    @MockitoBean RabbitTemplate rabbit;

    @BeforeEach
    void clean() {
        holds.deleteAll();
        events.deleteAll();
        when(organizers.me()).thenReturn(new OrganizerClient.OrganizerView(1L, "Sami Prod", "APPROVED"));
    }

    @Test
    void everyRestCallIsSentToRabbitEvenRefusedOnes() throws Exception {
        mvc.perform(get("/api/events")).andExpect(status().isOk());
        mvc.perform(get("/api/events/mine")).andExpect(status().isUnauthorized());
        verify(rabbit, timeout(5000)).convertAndSend(eq("rest-events"), eq("event-service.get.200"), contains("/api/events"));
        verify(rabbit, timeout(5000)).convertAndSend(eq("rest-events"), eq("event-service.get.401"), contains("/api/events/mine"));
    }

    @Test
    void rabbitDownDoesNotBreakTheApi() throws Exception {
        doThrow(new AmqpConnectException(new IllegalStateException("arrêté")))
                .when(rabbit).convertAndSend(anyString(), anyString(), any(Object.class));
        mvc.perform(get("/api/events")).andExpect(status().isOk());
        mvc.perform(get("/api/events")).andExpect(status().isOk());
    }

    @Test
    void draftAppearsInTheCatalogueOnlyOncePublished() throws Exception {
        Long id = service.create(request(10), "sami").getId();
        mvc.perform(get("/api/events")).andExpect(jsonPath("$.length()").value(0));
        assertThatThrownBy(() -> service.hold(id, "r", 1)).isInstanceOf(ResponseStatusException.class);

        service.publish(id, "sami");
        mvc.perform(get("/api/events")).andExpect(jsonPath("$[0].title").value("Jazz"));
    }

    @Test
    void holdAndReleaseAreIdempotent() {
        Long id = published(2);
        service.hold(id, "r-1", 2);
        assertThat(service.hold(id, "r-1", 2).getStatus()).isEqualTo(EventStatus.SOLD_OUT);
        assertThatThrownBy(() -> service.hold(id, "r-2", 1)).isInstanceOf(ResponseStatusException.class);

        service.release(id, "r-1");
        service.release(id, "r-1");
        assertThat(service.get(id, null).getSeatsLeft()).isEqualTo(2);
        assertThat(service.get(id, null).getStatus()).isEqualTo(EventStatus.PUBLISHED);
    }

    @Test
    void simultaneousBookingsNeverOversell() throws Exception {
        Long id = published(5);
        var sold = new AtomicInteger();
        var pool = Executors.newFixedThreadPool(10);
        for (int i = 0; i < 30; i++) {
            String reservation = "r-" + i;
            pool.submit(() -> {
                service.hold(id, reservation, 1);
                sold.incrementAndGet();
            });
        }
        pool.shutdown();
        assertThat(pool.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
        assertThat(sold).hasValue(5);
        assertThat(service.get(id, null).getSeatsLeft()).isZero();
    }

    @Test
    void capacityCannotDropBelowHeldSeats() {
        Long id = published(5);
        service.hold(id, "r-1", 3);
        assertThatThrownBy(() -> service.update(id, request(2), "sami")).isInstanceOf(ResponseStatusException.class);
        assertThat(service.update(id, request(4), "sami").getSeatsLeft()).isEqualTo(1);
    }

    @Test
    void invalidEventIsRejected() throws Exception {
        mvc.perform(post("/api/events").with(jwt()).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/events/999999")).andExpect(status().isNotFound());
    }

    @Test
    void onlyAnApprovedOrganizerCreatesEvents() {
        when(organizers.me()).thenReturn(new OrganizerClient.OrganizerView(1L, "Sami Prod", "PENDING"));
        assertThatThrownBy(() -> service.create(request(5), "sami")).hasMessageContaining("403");
        when(organizers.me()).thenThrow(mock(FeignException.NotFound.class));
        assertThatThrownBy(() -> service.create(request(5), "lina")).hasMessageContaining("403");
        doThrow(new IllegalStateException("arrêté")).when(organizers).me();
        assertThatThrownBy(() -> service.create(request(5), "sami")).hasMessageContaining("503");
    }

    @Test
    void draftsAndChangesBelongToTheirOwner() throws Exception {
        Long id = service.create(request(5), "sami").getId();
        mvc.perform(get("/api/events/{id}", id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/events/{id}", id).with(jwt().jwt(j -> j.subject("sami")))).andExpect(status().isOk());
        mvc.perform(patch("/api/events/{id}/publish", id)).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/events/{id}/publish", id).with(jwt().jwt(j -> j.subject("lina")))).andExpect(status().isNotFound());
        mvc.perform(get("/api/events/mine")).andExpect(status().isUnauthorized());
    }

    @Test
    void seatsAreHeldOnlyByServices() throws Exception {
        Long id = published(5);
        var hold = put("/api/events/{id}/holds/r-1", id).contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}");
        mvc.perform(hold.with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))).andExpect(status().isForbidden());
        mvc.perform(put("/api/events/{id}/holds/r-1", id).contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_SERVICE")))).andExpect(status().isOk());
    }

    private Long published(int capacity) {
        return service.publish(service.create(request(capacity), "sami").getId(), "sami").getId();
    }

    private static EventRequest request(int capacity) {
        return new EventRequest("Jazz", null, "Musique", "Carthage",
                LocalDateTime.now().plusDays(30), new BigDecimal("45.000"), capacity);
    }
}
