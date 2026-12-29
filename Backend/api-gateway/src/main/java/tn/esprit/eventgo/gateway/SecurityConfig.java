package tn.esprit.eventgo.gateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** Token Keycloak exigé partout, sauf ce qui est ouvert ici. SERVICE est réservé aux autres microservices. */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())   // pas de cookie : le token est dans l'en-tête Authorization
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/health", "/actuator/health/**", "/error").permitAll()
                        // Réservé aux appels entre services, jamais depuis l'extérieur
                        .requestMatchers("/api/events/*/holds/**", "/api/reservations/stats").denyAll()
                        .requestMatchers(HttpMethod.POST, "/api/payments").denyAll()
                        .requestMatchers("/api/organizers/me", "/api/events/mine").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/events", "/api/events/*", "/api/organizers/*").permitAll()
                        .anyRequest().authenticated())
                .build();
    }
}
