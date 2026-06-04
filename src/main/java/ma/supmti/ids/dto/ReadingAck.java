package ma.supmti.ids.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Lightweight acknowledgement returned immediately after a reading is accepted. */
@Schema(description = "Acknowledgement that a reading was stored and queued for analysis")
public record ReadingAck(
        Long readingId,
        String roomCode,
        String status   // always "received"
) {
    public static ReadingAck received(Long readingId, String roomCode) {
        return new ReadingAck(readingId, roomCode, "received");
    }
}
