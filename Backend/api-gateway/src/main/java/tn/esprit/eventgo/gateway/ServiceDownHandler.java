package tn.esprit.eventgo.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

/** Service absent de l'annuaire ou qui ne répond pas : 503 clair plutôt que 500. */
@RestControllerAdvice
public class ServiceDownHandler {

    @ExceptionHandler({HttpServerErrorException.class, ResourceAccessException.class})
    ProblemDetail serviceDown() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Ce service est indisponible pour le moment, réessayez dans un instant");
    }
}
