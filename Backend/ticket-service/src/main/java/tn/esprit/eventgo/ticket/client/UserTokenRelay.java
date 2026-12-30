package tn.esprit.eventgo.ticket.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Transmet le token de l'utilisateur : le service appelé applique les droits de cette personne. */
public class UserTokenRelay {

    @Bean
    RequestInterceptor userToken() {
        return request -> {
            if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken user) {
                request.header("Authorization", "Bearer " + user.getToken().getTokenValue());
            }
        };
    }
}
