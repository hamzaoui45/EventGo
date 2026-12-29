package tn.esprit.eventgo.notification.delivery;

/** PENDING : à envoyer. SENDING : pris par un worker. FAILED : essais épuisés, retry manuel. */
public enum DeliveryStatus {
    PENDING, SENDING, SENT, FAILED
}
