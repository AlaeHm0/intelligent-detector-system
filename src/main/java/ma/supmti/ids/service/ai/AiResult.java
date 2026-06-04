package ma.supmti.ids.service.ai;

import ma.supmti.ids.domain.enums.RoomStatus;

/**
 * Outcome of an AI analysis: the predicted next temperature, a status
 * classification, a short cause, a longer diagnosis/recommended action, a
 * confidence in [0,1], and a brief narrative report.
 */
public record AiResult(
        double predictedTemp,
        RoomStatus status,
        String cause,
        String diagnosis,
        double confidence,
        String report
) {
}
