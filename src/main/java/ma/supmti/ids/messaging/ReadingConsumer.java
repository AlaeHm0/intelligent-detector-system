package ma.supmti.ids.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.supmti.ids.service.analysis.AnalysisService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Background worker: consumes queued readings and runs the AI analysis pipeline.
 * This is the Spring/RabbitMQ equivalent of the "Queue Worker" in the brief.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReadingConsumer {

    private final AnalysisService analysisService;

    @RabbitListener(queues = "${app.messaging.queue}")
    public void onReading(ReadingMessage message) {
        log.debug("Worker received reading {}", message.readingId());
        analysisService.processReading(message.readingId());
    }
}
