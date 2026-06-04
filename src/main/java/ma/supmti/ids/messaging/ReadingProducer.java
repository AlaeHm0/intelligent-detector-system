package ma.supmti.ids.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.supmti.ids.config.AppProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/** Publishes a {@link ReadingMessage} to the readings exchange after ingestion. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReadingProducer {

    private final RabbitTemplate rabbitTemplate;
    private final AppProperties appProperties;

    public void publish(Long readingId) {
        AppProperties.Messaging m = appProperties.messaging();
        log.debug("Publishing reading {} to exchange '{}' (key '{}')",
                readingId, m.exchange(), m.routingKey());
        rabbitTemplate.convertAndSend(m.exchange(), m.routingKey(), new ReadingMessage(readingId));
    }
}
