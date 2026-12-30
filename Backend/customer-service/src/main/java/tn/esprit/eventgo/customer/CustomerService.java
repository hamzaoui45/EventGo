package tn.esprit.eventgo.customer;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    static final String ROUTING_KEY = "customer-events";

    private final CustomerRepository customers;
    private final MongoTemplate mongo;
    private final TicketClient tickets;
    private final EventPublisher publisher;

    /** Appelé à chaque connexion : crée le profil la première fois, puis garde nom et email à jour. */
    public Customer signIn(String id, String name, String email) {
        Customer customer = change(id, new Update()
                .set("name", name)
                .set("email", email)
                .setOnInsert("status", CustomerStatus.ACTIVE)
                .setOnInsert("welcomed", false)
                .setOnInsert("preferences", new Customer.Preferences(null, List.of()))
                .setOnInsert("createdAt", Instant.now()), true);
        if (!customer.isWelcomed()) {
            welcome(customer);
        }
        return customer;
    }

    public Customer get(String id) {
        return customers.findById(id).orElseThrow(CustomerService::notFound);
    }

    public List<Customer> all() {
        return customers.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    public Customer update(String id, ProfileRequest request) {
        return change(id, new Update()
                .set("phone", request.phone())
                .set("preferences", new Customer.Preferences(request.city(), request.categories())), false);
    }

    public Customer setStatus(String id, CustomerStatus status) {
        return change(id, Update.update("status", status), false);
    }

    public List<Map<String, Object>> reservations(String id) {
        try {
            return tickets.reservationsOf(id);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Historique indisponible pour le moment", e);
        }
    }

    private void welcome(Customer c) {
        try {
            publisher.publish(ROUTING_KEY, new DomainEvent("WelcomeCustomer-" + c.getId(), "WelcomeCustomer", Instant.now(),
                    c.getId(), new DomainEvent.Recipient(c.getId(), c.getName(), c.getEmail()), Map.of()));
            change(c.getId(), Update.update("welcomed", true), false);
        } catch (EventPublisher.PublishException e) {
            log.warn("Bienvenue non publiée pour {}, nouvel essai à la prochaine connexion", c.getId());
        }
    }

    private Customer change(String id, Update update, boolean createIfMissing) {
        Customer changed = mongo.findAndModify(query(where("_id").is(id)), update,
                FindAndModifyOptions.options().returnNew(true).upsert(createIfMissing), Customer.class);
        if (changed == null) {
            throw notFound();
        }
        return changed;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Client introuvable");
    }
}
