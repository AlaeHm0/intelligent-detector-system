package ma.supmti.ids.service.ingestion;

/**
 * Raised after a reading has been persisted. A transactional listener forwards
 * it to RabbitMQ only once the surrounding transaction commits, so the worker
 * never sees a row that was rolled back.
 */
public record ReadingPersistedEvent(Long readingId) {
}
