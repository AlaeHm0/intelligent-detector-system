package ma.supmti.ids.messaging;

import java.io.Serializable;

/**
 * Message placed on the queue once a reading is persisted. We carry only the id
 * (not the whole payload) so the worker reads the authoritative row from the DB.
 */
public record ReadingMessage(Long readingId) implements Serializable {
}
