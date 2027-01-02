/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiConfiguration
 */

package io.github.natank25.backend.connectors.area.ai;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * The HTTP settings of the calls to the AI service. They differ from the shared builder in two points:
 *
 * <ul>
 *   <li>HTTP/1.1 only. By default the Java client asks to change to HTTP/2 ({@code Upgrade: h2c}), which the AI
 *       service refuses with a warning in its logs.
 *   <li>A longer read timeout. The model has {@code AI_TIMEOUT_SECONDS} (20 seconds by default) to answer, so the
 *       shared 10 seconds would cut the call first, and the user would not see the AI message.
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
class AiConfiguration {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    // Longer than the time limit of the model (20 s), shorter than the step timeout of the engine (30 s).
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(25);

    @Bean
    AiClient aiClient(AiProperties properties, RestClient.Builder http) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(CONNECT_TIMEOUT)
                .build());
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return new AiClient(properties, http.clone().requestFactory(requestFactory));
    }
}
