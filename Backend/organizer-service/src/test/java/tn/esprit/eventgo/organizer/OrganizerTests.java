package tn.esprit.eventgo.organizer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = "spring.kafka.admin.auto-create=false")
@AutoConfigureMockMvc
@Testcontainers
class OrganizerTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    static final String BODY = "{\"displayName\":\"Sami Prod\",\"description\":\"Concerts\"}";

    @Autowired MockMvc mvc;
    @Autowired OrganizerRepository organizers;
    @MockitoBean EventClient events;
    @MockitoBean TicketClient tickets;
    @MockitoBean EventPublisher publisher;

    @BeforeEach
    void clean() {
        organizers.deleteAll();
    }

    @Test
    void approvalIsReservedToAdminsAndNotifiesOnce() throws Exception {
        Long id = createdBy("sami");
        mvc.perform(patch("/api/organizers/{id}/approve", id).with(user("sami"))).andExpect(status().isForbidden());
        mvc.perform(patch("/api/organizers/{id}/approve", id).with(admin())).andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(patch("/api/organizers/{id}/suspend", id).with(admin())).andExpect(jsonPath("$.status").value("SUSPENDED"));
        mvc.perform(patch("/api/organizers/{id}/approve", id).with(admin())).andExpect(status().isOk());

        verify(publisher, times(1)).publish(eq("organizer-events"), argThat(e -> e.type().equals("OrganizerApproved")
                && e.recipient().email().equals("sami@example.com")));
    }

    @Test
    void kafkaDownLeavesTheProfilePending() throws Exception {
        Long id = createdBy("sami");
        doThrow(new EventPublisher.PublishException(null)).when(publisher).publish(any(), any());
        mvc.perform(patch("/api/organizers/{id}/approve", id).with(admin())).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/organizers/{id}", id)).andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void onlyTheOwnerEditsAndThePublicProfileHidesTheEmail() throws Exception {
        Long id = createdBy("sami");
        mvc.perform(post("/api/organizers").with(user("sami")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/organizers/{id}", id).with(user("lina")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/organizers/{id}", id)).andExpect(status().isOk()).andExpect(jsonPath("$.email").doesNotExist());
        mvc.perform(get("/api/organizers")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/organizers").with(user("lina"))).andExpect(status().isForbidden());
    }

    @Test
    void statsJoinEventsAndSalesAndStayPrivate() throws Exception {
        Long id = createdBy("sami");
        when(events.mine()).thenReturn(List.of(event(1L, id), event(2L, id)));
        when(tickets.sales(List.of(1L, 2L))).thenReturn(List.of(new TicketClient.Sales(1L, 3, new BigDecimal("135.000"))));

        mvc.perform(get("/api/organizers/{id}/stats", id).with(user("sami")))
                .andExpect(jsonPath("$[0].seatsSold").value(3)).andExpect(jsonPath("$[0].revenue").value(135.0))
                .andExpect(jsonPath("$[1].seatsSold").value(0));
        mvc.perform(get("/api/organizers/{id}/stats", id).with(user("lina"))).andExpect(status().isNotFound());

        when(events.mine()).thenThrow(new IllegalStateException("arrêté"));
        mvc.perform(get("/api/organizers/{id}/stats", id).with(user("sami"))).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/organizers/me").with(user("sami"))).andExpect(status().isOk());
    }

    private Long createdBy(String name) throws Exception {
        mvc.perform(post("/api/organizers").with(user(name)).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"));
        return organizers.findByUserId(name).orElseThrow().getId();
    }

    private static EventClient.EventView event(Long id, Long organizerId) {
        return new EventClient.EventView(id, organizerId, "Jazz", null, "Musique", "Carthage",
                LocalDateTime.now().plusDays(3), new BigDecimal("45"), 10, 7, "PUBLISHED");
    }

    private static RequestPostProcessor user(String name) {
        return jwt().jwt(j -> j.subject(name).claim("email", name + "@example.com"));
    }

    private static RequestPostProcessor admin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
