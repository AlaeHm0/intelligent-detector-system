package ma.supmti.ids.service.ingestion;

import lombok.RequiredArgsConstructor;
import ma.supmti.ids.messaging.ReadingProducer;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Forwards persisted readings to RabbitMQ once (and only if) the ingestion
 * transaction commits — guaranteeing the worker can always load the row.
 */
@Component
@RequiredArgsConstructor
public class ReadingDispatchListener {

    private final ReadingProducer readingProducer;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReadingPersisted(ReadingPersistedEvent event) {
        readingProducer.publish(event.readingId());
    }
}
