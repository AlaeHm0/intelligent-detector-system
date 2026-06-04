package ma.supmti.ids.service.notify;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.supmti.ids.domain.enums.RoomStatus;
import ma.supmti.ids.dto.AnalysisResponse;
import ma.supmti.ids.web.ws.DashboardSocketPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Emits alerts when a critical condition is detected. Currently logs and pushes
 * to the dashboard alert topic; a push-notification (FCM) channel is a TODO.
 * Runs asynchronously so alerting never slows the analysis pipeline.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final DashboardSocketPublisher socketPublisher;

    @Async
    public void notifyIfCritical(AnalysisResponse analysis) {
        if (analysis.status() != RoomStatus.DANGER) {
            return;
        }
        log.warn("🔥 DANGER alert — room {} at {}°C (predicted {}°C): {}",
                analysis.roomCode(), analysis.currentTemp(), analysis.predictedTemp(), analysis.cause());
        socketPublisher.publishAlert(analysis);
        // TODO(notifications): integrate FCM/push for off-dashboard alerting (see TODO.md).
    }
}
