package tn.esprit.eventgo.ticket.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/** Appelle avec le compte technique du service (rôle SERVICE), même sans utilisateur connecté. */
public class ServiceToken {

    @Bean
    RequestInterceptor addServiceToken(ClientRegistrationRepository registrations, OAuth2AuthorizedClientService clients) {
        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients);
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder().clientCredentials().build());
        var asService = OAuth2AuthorizeRequest.withClientRegistrationId("eventgo").principal("ticket-service").build();
        return request -> request.header("Authorization",
                "Bearer " + manager.authorize(asService).getAccessToken().getTokenValue());
    }
}
