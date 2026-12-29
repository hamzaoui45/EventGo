package tn.esprit.eventgo.gateway;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

/** Aucun service n'est démarré : une requête autorisée finit en 503, une requête refusée en 401 ou 403. */
@SpringBootTest
@AutoConfigureMockMvc
class GatewaySecurityTests {

    @Autowired MockMvc mvc;

    @Test
    void theCatalogueIsPublicAndTheRestNeedsALogin() throws Exception {
        mvc.perform(get("/api/events")).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/events/mine")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/reservations")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/reservations").with(jwt())).andExpect(status().isServiceUnavailable());
    }

    @Test
    void internalEndpointsAreNeverReachableFromOutside() throws Exception {
        var service = jwt().authorities(new SimpleGrantedAuthority("ROLE_SERVICE"));
        mvc.perform(put("/api/events/1/holds/r-1").with(service)).andExpect(status().isForbidden());
        mvc.perform(post("/api/payments").with(service)).andExpect(status().isForbidden());
        mvc.perform(get("/api/reservations/stats").with(service)).andExpect(status().isForbidden());
    }
}
