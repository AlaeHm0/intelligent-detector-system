package ma.supmti.ids.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import ma.supmti.ids.config.AppProperties;
import ma.supmti.ids.domain.entity.SensorReading;
import ma.supmti.ids.domain.enums.RoomStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * LLM-backed engine, enabled only when {@code app.ai.provider=openai}. Sends the
 * room context to an OpenAI-compatible chat-completions endpoint and parses a
 * strict JSON response.
 *
 * <p>Marked {@link Primary} so it wins over {@link LocalStatisticalEngine} when
 * active. Any failure (missing key, network, bad JSON) transparently falls back
 * to the local engine, so the system never breaks because of the LLM.
 */
@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "openai")
public class OpenAiEngine implements AiAnalysisService {

    private final AppProperties props;
    private final LocalStatisticalEngine fallback;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public OpenAiEngine(AppProperties props, LocalStatisticalEngine fallback, ObjectMapper objectMapper) {
        this.props = props;
        this.fallback = fallback;
        this.objectMapper = objectMapper;
        AppProperties.Ai.OpenAi cfg = props.ai().openai();
        this.restClient = RestClient.builder()
                .baseUrl(cfg.baseUrl())
                .defaultHeader("Authorization", "Bearer " + cfg.apiKey())
                .requestFactory(timeoutFactory(cfg.timeoutSeconds()))
                .build();
    }

    @Override
    public AiResult analyze(SensorReading current, List<SensorReading> history) {
        AppProperties.Ai.OpenAi cfg = props.ai().openai();
        if (cfg.apiKey() == null || cfg.apiKey().isBlank()) {
            log.warn("app.ai.provider=openai but OPENAI_API_KEY is empty; using local engine");
            return fallback.analyze(current, history);
        }
        try {
            String content = callLlm(current, history, cfg);
            return parse(content, current, history);
        } catch (Exception ex) {
            log.warn("OpenAI analysis failed ({}); falling back to local engine", ex.getMessage());
            return fallback.analyze(current, history);
        }
    }

    private String callLlm(SensorReading current, List<SensorReading> history,
                           AppProperties.Ai.OpenAi cfg) {
        String historyCsv = history.stream()
                .map(r -> String.format(Locale.US, "%.1f", r.getTemperature()))
                .collect(Collectors.joining(", "));

        String prompt = """
                You are an HVAC anomaly-detection assistant. Analyse this room sensor data.
                Room: %s
                Current temperature: %.1f C
                Humidity: %s
                Motion: %s
                Device health: %s
                Recent temperatures (newest first): [%s]

                Respond with ONLY a JSON object, no prose:
                {
                  "predicted": <number, next temperature in C>,
                  "status": "NORMAL" | "WARNING" | "DANGER",
                  "cause": "<short cause>",
                  "diagnosis": "<one-sentence recommended action>",
                  "confidence": <number between 0 and 1>,
                  "report": "<two-sentence summary>"
                }
                """.formatted(
                current.getRoom().getCode(),
                current.getTemperature(),
                current.getHumidity() == null ? "n/a" : current.getHumidity() + "%",
                current.isMotion(),
                current.getDeviceHealth(),
                historyCsv);

        Map<String, Object> body = Map.of(
                "model", cfg.model(),
                "temperature", 0.2,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(Map.of("role", "user", "content", prompt)));

        JsonNode response = restClient.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        return response.path("choices").path(0).path("message").path("content").asText();
    }

    private AiResult parse(String content, SensorReading current, List<SensorReading> history)
            throws Exception {
        JsonNode ai = objectMapper.readTree(content);
        AiResult local = fallback.analyze(current, history); // for sane defaults

        double predicted = ai.path("predicted").asDouble(local.predictedTemp());
        RoomStatus status = parseStatus(ai.path("status").asText(), local.status());
        String cause = textOr(ai.path("cause"), local.cause());
        String diagnosis = textOr(ai.path("diagnosis"), local.diagnosis());
        double confidence = ai.path("confidence").asDouble(local.confidence());
        String report = textOr(ai.path("report"), local.report());

        return new AiResult(predicted, status, cause, diagnosis,
                Math.max(0, Math.min(1, confidence)), report);
    }

    private static RoomStatus parseStatus(String value, RoomStatus fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return RoomStatus.valueOf(value.trim().toUpperCase(Locale.US));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private static String textOr(JsonNode node, String fallback) {
        return node.isMissingNode() || node.isNull() || node.asText().isBlank()
                ? fallback : node.asText();
    }

    private static org.springframework.http.client.ClientHttpRequestFactory timeoutFactory(int seconds) {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(seconds).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(seconds).toMillis());
        return factory;
    }
}
