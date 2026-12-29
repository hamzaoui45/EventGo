package tn.esprit.eventgo.customer;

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

import java.util.List;
import java.util.Map;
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
import org.testcontainers.mongodb.MongoDBContainer;

@SpringBootTest(properties = "spring.kafka.admin.auto-create=false")
@AutoConfigureMockMvc
@Testcontainers
class CustomerTests {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8.0");

    @Autowired MockMvc mvc;
    @Autowired CustomerRepository customers;
    @MockitoBean TicketClient tickets;
    @MockitoBean EventPublisher publisher;

    @BeforeEach
    void clean() {
        customers.deleteAll();
    }

    @Test
    void profileIsCreatedOnceAndWelcomedOnceEvenAfterAKafkaOutage() throws Exception {
        doThrow(new EventPublisher.PublishException(null)).doNothing().when(publisher).publish(any(), any());
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/customers").with(user("lina"))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ACTIVE")).andExpect(jsonPath("$.email").value("lina@example.com"));
        }
        verify(publisher, times(2)).publish(eq("customer-events"), argThat(e -> e.type().equals("WelcomeCustomer")));
    }

    @Test
    void signingInAgainKeepsPreferencesAndBlocking() throws Exception {
        mvc.perform(post("/api/customers").with(user("lina")));
        mvc.perform(put("/api/customers/lina").with(user("lina")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"+216 20 000 000\",\"city\":\"Tunis\",\"categories\":[\"Musique\"]}")).andExpect(status().isOk());
        mvc.perform(patch("/api/customers/lina/block").with(admin())).andExpect(jsonPath("$.status").value("BLOCKED"));

        mvc.perform(post("/api/customers").with(user("lina"))).andExpect(jsonPath("$.status").value("BLOCKED"))
                .andExpect(jsonPath("$.preferences.city").value("Tunis"));
    }

    @Test
    void aProfileIsPrivateAndBlockingIsForAdmins() throws Exception {
        mvc.perform(post("/api/customers").with(user("lina")));
        mvc.perform(get("/api/customers/lina")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/customers/lina").with(user("sami"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/customers/lina").with(admin())).andExpect(status().isOk());
        mvc.perform(get("/api/customers").with(user("lina"))).andExpect(status().isForbidden());
        mvc.perform(patch("/api/customers/lina/block").with(user("lina"))).andExpect(status().isForbidden());
        mvc.perform(patch("/api/customers/personne/block").with(admin())).andExpect(status().isNotFound());
    }

    @Test
    void historyIsUnavailableButTheProfileStillWorksWhenTicketServiceIsDown() throws Exception {
        mvc.perform(post("/api/customers").with(user("lina")));
        when(tickets.reservationsOf("lina")).thenReturn(List.of(Map.of("id", "r-1")));
        mvc.perform(get("/api/customers/lina/reservations").with(user("lina"))).andExpect(jsonPath("$[0].id").value("r-1"));

        when(tickets.reservationsOf("lina")).thenThrow(new IllegalStateException("arrêté"));
        mvc.perform(get("/api/customers/lina/reservations").with(user("lina"))).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/customers/lina").with(user("lina"))).andExpect(status().isOk());
    }

    private static RequestPostProcessor user(String name) {
        return jwt().jwt(j -> j.subject(name).claim("name", name).claim("email", name + "@example.com"));
    }

    private static RequestPostProcessor admin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
