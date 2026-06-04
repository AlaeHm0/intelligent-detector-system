package ma.supmti.ids.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import org.springframework.context.annotation.Configuration;

/** OpenAPI / Swagger UI metadata. UI served at /swagger-ui.html. */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Intelligent Detector System API",
                version = "v1",
                description = "Ingests room sensor readings, runs AI analysis (prediction, "
                        + "status, cause), and serves the live dashboard.",
                contact = @Contact(name = "SUPMTI — Intelligent Detector System"),
                license = @License(name = "MIT")
        )
)
public class OpenApiConfig {
}
