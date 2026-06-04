package ma.supmti.ids.web.ws;

import lombok.RequiredArgsConstructor;
import ma.supmti.ids.dto.AnalysisResponse;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/** Pushes analysis updates and alerts to subscribed dashboards over STOMP. */
@Component
@RequiredArgsConstructor
public class DashboardSocketPublisher {

    public static final String TOPIC_ROOMS = "/topic/rooms";
    public static final String TOPIC_ALERTS = "/topic/alerts";

    private final SimpMessagingTemplate messagingTemplate;

    /** Every new analysis is broadcast so the heat-map tile + reports table update live. */
    public void publishRoomUpdate(AnalysisResponse analysis) {
        messagingTemplate.convertAndSend(TOPIC_ROOMS, analysis);
    }

    /** Critical-condition alerts go to a dedicated topic for the alert banner. */
    public void publishAlert(AnalysisResponse analysis) {
        messagingTemplate.convertAndSend(TOPIC_ALERTS, analysis);
    }
}
