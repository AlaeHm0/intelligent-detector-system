package ma.supmti.ids.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import ma.supmti.ids.domain.enums.RoomStatus;

import java.time.Instant;

/** AI analysis result for a single reading (used by REST + WebSocket payloads). */
@Schema(description = "AI analysis report for one reading")
public record AnalysisResponse(
        Long id,
        String roomCode,
        String roomName,
        double currentTemp,
        double predictedTemp,
        RoomStatus status,
        String cause,
        String diagnosis,
        double confidence,
        String report,
        Instant createdAt
) {
}
