package tn.esprit.eventgo.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import tn.esprit.eventgo.notification.delivery.DeliveryStatus;
import tn.esprit.eventgo.notification.delivery.Notification;
import tn.esprit.eventgo.notification.delivery.NotificationRepository;

/** Vrais Kafka et MongoDB (Docker), faux serveur mail que l'on peut couper. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class BookingNotificationTests {

    @Container
    @ServiceConnection
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.1.1");

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8.0");

    static final GreenMail MAIL = new GreenMail(new ServerSetup(3025, "127.0.0.1", "smtp"));

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry r) {
        r.add("spring.mail.host", () -> "127.0.0.1");
        r.add("spring.mail.port", () -> 3025);
        r.add("eventgo.notification.poll-interval", () -> "100ms");
        r.add("eventgo.notification.first-retry-delay", () -> "100ms");
        r.add("eventgo.notification.max-attempts", () -> 3);
    }

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired NotificationRepository notifications;
    @Autowired MockMvc mvc;

    @BeforeEach
    void startMail() {
        notifications.deleteAll();
        MAIL.start();
    }

    @AfterEach
    void stopMail() {
        MAIL.stop();
    }

    @Test
    void confirmedReservationSendsTheTicketByEmail() throws Exception {
        kafka.send("reservation-events", reservationConfirmed("e-1"));

        waitForMails(1);
        var mail = MAIL.getReceivedMessages()[0];
        assertThat(mail.getSubject()).isEqualTo("Votre billet pour Jazz à Carthage");
        assertThat(mail.getAllRecipients()[0]).hasToString("lina@example.com");
        assertThat(mail.getContent().toString()).contains("Bonjour Lina", "EVG-7K2P");
        waitForStatus(DeliveryStatus.SENT);
    }

    @Test
    void sameEventTwiceSendsOneEmail() {
        kafka.send("reservation-events", reservationConfirmed("e-2"));
        kafka.send("reservation-events", reservationConfirmed("e-2"));
        kafka.send("reservation-events", reservationConfirmed("e-3"));

        waitForMails(2);
        assertThat(notifications.findAll()).extracting(Notification::getEventId)
                .containsExactlyInAnyOrder("e-2", "e-3");
    }

    @Test
    void mailServerDownThenBackStillDelivers() throws Exception {
        MAIL.stop();
        kafka.send("reservation-events", reservationConfirmed("e-4"));
        Notification failed = waitForStatus(DeliveryStatus.FAILED);
        assertThat(failed.getAttempts()).isEqualTo(3);
        assertThat(failed.getLastError()).isNotBlank();

        MAIL.start();
        mvc.perform(post("/api/notifications/{id}/retry", failed.getId()).with(admin())).andExpect(status().isAccepted());

        waitForMails(1);
        waitForStatus(DeliveryStatus.SENT);
        mvc.perform(post("/api/notifications/{id}/retry", failed.getId()).with(admin())).andExpect(status().isConflict());
    }

    @Test
    void invalidEventIsSetAsideWithoutBlockingTheNext() {
        String broken = "{pas du json " + UUID.randomUUID();
        kafka.send("reservation-events", broken);
        kafka.send("reservation-events", reservationConfirmed("e-5").replace("\"ticketCode\"", "\"autre\""));
        kafka.send("reservation-events", reservationConfirmed("e-6"));

        waitForMails(1);
        assertThat(notifications.findAll()).extracting(Notification::getEventId).containsExactly("e-6");
        assertThat(deadLetters("reservation-events-dlt")).hasSize(2).contains(broken);
    }

    @Test
    void eventTypeWithoutTemplateIsIgnored() {
        kafka.send("reservation-events", reservationConfirmed("e-7").replace("ReservationConfirmed", "ReservationViewed"));
        kafka.send("reservation-events", reservationConfirmed("e-8"));

        waitForMails(1);
        assertThat(notifications.findAll()).extracting(Notification::getEventId).containsExactly("e-8");
    }

    @Test
    void testEndpointValidatesAndSends() throws Exception {
        mvc.perform(post("/api/notifications/test").with(admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Hamza\",\"email\":\"pas-un-email\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/notifications/test").with(admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Hamza\",\"email\":\"hamza@example.com\"}")).andExpect(status().isAccepted());

        waitForMails(1);
        waitForStatus(DeliveryStatus.SENT);
        mvc.perform(get("/api/notifications").with(admin()).param("status", "SENT"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/notifications/inconnu").with(admin())).andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminsSeeNotifications() throws Exception {
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications").with(jwt())).andExpect(status().isForbidden());
    }

    private static RequestPostProcessor admin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static String reservationConfirmed(String eventId) {
        return """
                {"eventId":"%s","type":"ReservationConfirmed","occurredAt":"%s","correlationId":"c-1",
                 "recipient":{"customerId":"42","name":"Lina","email":"lina@example.com"},
                 "data":{"reservationId":"r-1","eventTitle":"Jazz à Carthage","eventDate":"2027-01-15 20:00",
                         "location":"Tunis","quantity":2,"ticketCode":"EVG-7K2P"}}
                """.formatted(eventId, Instant.now());
    }

    private static void waitForMails(int count) {
        await().atMost(Duration.ofSeconds(20)).until(() -> MAIL.getReceivedMessages().length == count);
        // Laisse au worker le temps d'envoyer un éventuel email en trop.
        await().during(Duration.ofMillis(500)).atMost(Duration.ofSeconds(2))
                .until(() -> MAIL.getReceivedMessages().length == count);
    }

    private Notification waitForStatus(DeliveryStatus status) {
        return await().atMost(Duration.ofSeconds(20)).until(() -> notifications.findAll().stream()
                .filter(n -> n.getStatus() == status).findFirst().orElse(null), n -> n != null);
    }

    private static List<String> deadLetters(String topic) {
        try (var consumer = new KafkaConsumer<String, String>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"),
                new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(topic));
            var found = new java.util.ArrayList<String>();
            await().atMost(Duration.ofSeconds(15)).until(() -> {
                consumer.poll(Duration.ofMillis(200)).forEach(r -> found.add(r.value()));
                return found.size() >= 2;
            });
            return found;
        }
    }
}
