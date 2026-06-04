package ma.supmti.ids.domain.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * Self-reported health of a detector device. Parsed leniently from sensor
 * payloads (e.g. "ok", "OK", "degraded") so the simulator/firmware can send
 * free-form strings.
 */
public enum DeviceHealth {
    OK,
    DEGRADED,
    FAULT;

    @JsonCreator
    public static DeviceHealth fromString(String value) {
        if (value == null || value.isBlank()) {
            return OK;
        }
        try {
            return DeviceHealth.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return OK;
        }
    }
}
