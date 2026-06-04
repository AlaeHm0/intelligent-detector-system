package ma.supmti.ids.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Strongly-typed, validated binding of all {@code app.*} configuration.
 * Injected wherever tuning values are needed instead of scattering @Value lookups.
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Ai ai,
        Thresholds thresholds,
        Messaging messaging
) {

    /** AI engine selection and provider settings. */
    public record Ai(
            @NotBlank String provider,   // "local" | "openai"
            @Positive int historySize,   // number of past readings used as context
            OpenAi openai
    ) {
        public record OpenAi(
                String apiKey,
                String model,
                String baseUrl,
                int timeoutSeconds
        ) {}
    }

    /** Status classification thresholds (degrees Celsius). */
    public record Thresholds(
            double warningTemp,
            double dangerTemp,
            double rapidRiseDelta
    ) {}

    /** RabbitMQ topology names. */
    public record Messaging(
            @NotBlank String exchange,
            @NotBlank String queue,
            @NotBlank String routingKey
    ) {}
}
