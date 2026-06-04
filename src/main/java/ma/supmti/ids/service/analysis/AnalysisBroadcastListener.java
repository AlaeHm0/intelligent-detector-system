package ma.supmti.ids.service.analysis;

import lombok.RequiredArgsConstructor;
import ma.supmti.ids.service.notify.NotificationService;
import ma.supmti.ids.web.ws.DashboardSocketPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** After an analysis commits: push it to the live dashboard and raise alerts. */
@Component
@RequiredArgsConstructor
public class AnalysisBroadcastListener {

    private final DashboardSocketPublisher socketPublisher;
    private final NotificationService notificationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAnalysisStored(AnalysisStoredEvent event) {
        socketPublisher.publishRoomUpdate(event.analysis());
        notificationService.notifyIfCritical(event.analysis());
    }
}
