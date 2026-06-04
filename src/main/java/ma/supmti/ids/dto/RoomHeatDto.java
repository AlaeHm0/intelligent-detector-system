package ma.supmti.ids.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import ma.supmti.ids.domain.enums.RoomStatus;

import java.time.Instant;

/**
 * One tile of the live heat-map: a room plus its most recent analysis (if any).
 * Nullable analysis fields mean the room has no readings yet.
 */
@Schema(description = "Current heat-map state for a single room")
public record RoomHeatDto(
        String roomCode,
        String roomName,
        Integer floor,
        Double currentTemp,
        Double predictedTemp,
        RoomStatus status,
        String cause,
        Double confidence,
        Instant updatedAt
) {
}
