package ma.supmti.ids.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.supmti.ids.domain.enums.DeviceHealth;

import java.time.Instant;

/**
 * Incoming sensor sample posted by a detector (or the Python simulator).
 * Field names map to the snake_case payload from the brief
 * ({@code room_id}, {@code device_health}, ...).
 */
@Schema(description = "A sensor reading posted by a room detector")
public record ReadingRequest(

        @JsonProperty("room_id")
        @NotBlank
        @Schema(example = "Room_A", description = "Detector/room code")
        String roomId,

        @NotNull
        @DecimalMin("-50.0")
        @DecimalMax("150.0")
        @Schema(example = "42.5")
        Double temperature,

        @DecimalMin("0.0")
        @DecimalMax("100.0")
        @Schema(example = "55.0")
        Double humidity,

        @Schema(example = "true")
        Boolean motion,

        @JsonProperty("device_health")
        @Schema(example = "OK", description = "OK | DEGRADED | FAULT (parsed leniently)")
        DeviceHealth deviceHealth,

        @JsonProperty("recorded_at")
        @Schema(description = "Optional capture time; defaults to server receipt time")
        Instant recordedAt
) {
}
