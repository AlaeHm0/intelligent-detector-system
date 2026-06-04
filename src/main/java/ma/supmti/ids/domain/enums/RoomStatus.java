package ma.supmti.ids.domain.enums;

/**
 * Thermal status of a room as classified by the AI engine.
 * Ordering matters: {@link #DANGER} is the most severe.
 */
public enum RoomStatus {
    NORMAL,
    WARNING,
    DANGER
}
