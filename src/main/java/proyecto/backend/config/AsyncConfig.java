package proyecto.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Permite los métodos @Async: los correos se envían aparte para no hacer esperar a nadie. */
@Configuration
@EnableAsync
public class AsyncConfig {
}
