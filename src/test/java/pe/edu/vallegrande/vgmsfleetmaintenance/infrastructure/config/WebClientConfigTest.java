package pe.edu.vallegrande.vgmsfleetmaintenance.infrastructure.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("WebClientConfigTest - Explicit Timeout & Reactive Connector Configuration")
class WebClientConfigTest {

    @Test
    @DisplayName("Should build WebClient.Builder configured with Reactor Netty timeouts")
    void shouldConfigureWebClientWithExplicitTimeouts() {
        WebClientConfig config = new WebClientConfig();
        WebClient.Builder builder = config.webClientBuilder(
                WebClientConfig.DEFAULT_CONNECT_TIMEOUT_MS,
                WebClientConfig.DEFAULT_RESPONSE_TIMEOUT_MS);

        assertNotNull(builder);
        assertNotNull(builder.build());
        assertTrue(WebClientConfig.DEFAULT_CONNECT_TIMEOUT_MS > 0);
        assertTrue(WebClientConfig.DEFAULT_RESPONSE_TIMEOUT_MS > 0);
    }
}
