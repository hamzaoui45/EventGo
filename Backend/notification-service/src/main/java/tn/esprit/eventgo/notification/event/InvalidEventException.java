package tn.esprit.eventgo.notification.event;

/** L'événement ne pourra jamais être traité : inutile de réessayer. */
public class InvalidEventException extends RuntimeException {
    public InvalidEventException(String message) {
        super(message);
    }
}
