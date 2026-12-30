package tn.esprit.eventgo.ticket.messaging;

import jakarta.annotation.PreDestroy;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tn.esprit.eventgo.ticket.config.RestEventConfig;
import tools.jackson.databind.json.JsonMapper;

/**
 * Envoie chaque appel REST de ce service dans RabbitMQ, même refusé (401, 403) : il passe avant la sécurité.
 * L'envoi se fait à part : RabbitMQ arrêté ne ralentit ni ne bloque l'API, ces messages sont alors perdus.
 * Ni token, ni contenu, ni paramètres d'URL dans le message.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RestEventFilter extends OncePerRequestFilter {

    public record RestCall(String service, String method, String path, int status, long durationMs, Instant occurredAt) {
    }

    private final RabbitTemplate rabbit;
    private final JsonMapper json;
    private final String service;
    private final ThreadPoolExecutor sender = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(1000), new ThreadPoolExecutor.DiscardPolicy());
    private volatile boolean down;

    public RestEventFilter(RabbitTemplate rabbit, JsonMapper json, @Value("${spring.application.name}") String service) {
        this.rabbit = rabbit;
        this.json = json;
        this.service = service;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        int status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;   // si une exception traverse le filtre
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            var call = new RestCall(service, request.getMethod(), request.getRequestURI(), status,
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), Instant.now());
            sender.execute(() -> send(call));
        }
    }

    /** Clé de routage : service.méthode.statut, par exemple "event-service.get.200". */
    private void send(RestCall call) {
        try {
            rabbit.convertAndSend(RestEventConfig.REST_EVENTS,
                    call.service() + "." + call.method().toLowerCase() + "." + call.status(), json.writeValueAsString(call));
            down = false;
        } catch (RuntimeException e) {
            if (!down) {
                log.warn("Appels REST non envoyés à RabbitMQ : {}", e.getMessage());
            }
            down = true;
        }
    }

    @PreDestroy
    void stop() {
        sender.shutdown();
    }
}
