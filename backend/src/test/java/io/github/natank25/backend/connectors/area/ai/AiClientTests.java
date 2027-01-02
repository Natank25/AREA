/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiClientTests
 */

package io.github.natank25.backend.connectors.area.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.connectors.StepException;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** The client of the AI service, against a fake AI service. */
class AiClientTests {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();
    private final AiClient client = new AiClient(properties(), builder);

    private static AiProperties properties() {
        AiProperties properties = new AiProperties();
        properties.setUrl("http://ai:8000");
        return properties;
    }

    @Test
    void sendsTheRequestOfTheContractAndGivesTheOutputs() throws StepException {
        server.expect(requestTo("http://ai:8000/v1/generate"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                    {"useCase": "classify", "input": "The server is down", "outputKeys": ["category"], "dryRun": false}
                    """))
                .andRespond(withSuccess("""
                    {"outputs": {"category": "urgent"}, "provider": "deterministic", "request": null}
                    """, MediaType.APPLICATION_JSON));

        assertThat(client.generate("classify", "The server is down", List.of("category")))
                .containsExactly(java.util.Map.entry("category", "urgent"));
        server.verify();
    }

    @Test
    void aRefusedRequestIsPermanentAndGivesTheReasonOfTheService() {
        server.expect(requestTo("http://ai:8000/v1/generate"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                            {"code": "input_too_large", "message": "The input has more than 10000 characters."}
                            """));

        assertThatThrownBy(() -> client.generate("classify", "secret text", List.of("category")))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isFalse())
                .hasMessageContaining("input_too_large")
                .hasMessageNotContaining("secret text");
    }

    @Test
    void anUnavailableProviderIsRetryable() {
        server.expect(requestTo("http://ai:8000/v1/generate"))
                .andRespond(withStatus(HttpStatus.GATEWAY_TIMEOUT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                            {"code": "provider_timeout", "message": "The provider did not answer in time."}
                            """));

        assertThatThrownBy(() -> client.generate("classify", "hi", List.of("category")))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isTrue())
                .hasMessageContaining("provider_timeout");
    }

    @Test
    void anAiServiceThatCannotBeReachedIsRetryable() {
        server.expect(requestTo("http://ai:8000/v1/generate"))
                .andRespond(withException(new IOException("Connection refused")));

        assertThatThrownBy(() -> client.generate("classify", "hi", List.of("category")))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isTrue())
                .hasMessage("The AI service cannot be reached");
    }

    @Test
    void anErrorWithoutTheShapeOfTheContractGivesTheStatus() {
        server.expect(requestTo("http://ai:8000/v1/generate"))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY).body("<html>proxy error</html>"));

        assertThatThrownBy(() -> client.generate("classify", "hi", List.of("category")))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isTrue())
                .hasMessageContaining("status 502");
    }

    @Test
    void anAnswerWithoutADeclaredKeyIsPermanent() {
        server.expect(requestTo("http://ai:8000/v1/generate")).andRespond(withSuccess("""
            {"outputs": {}, "provider": "deterministic", "request": null}
            """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generate("classify", "hi", List.of("category")))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isFalse())
                .hasMessage("The AI service did not give every declared key");
    }

    @Test
    void anInvalidAnswerOfTheModelIsPermanent() {
        server.expect(requestTo("http://ai:8000/v1/generate"))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                            {"code": "invalid_output", "message": "The model did not give a JSON object."}
                            """));

        assertThatThrownBy(() -> client.generate("classify", "hi", List.of("category")))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isFalse())
                .hasMessageContaining("invalid_output");
    }

    @Test
    void theIdentityHoldsEveryHealthFieldExceptTheStatus() throws StepException {
        server.expect(requestTo("http://ai:8000/v1/health")).andRespond(withSuccess("""
            {"status": "ok", "provider": "ollama", "promptVersion": "2026-12-29", "model": "qwen2.5:7b"}
            """, MediaType.APPLICATION_JSON));

        assertThat(client.identity()).isEqualTo("{model=qwen2.5:7b, promptVersion=2026-12-29, provider=ollama}");
    }

    @Test
    void anIdentityWithoutTheAiServiceIsRetryable() {
        server.expect(requestTo("http://ai:8000/v1/health"))
                .andRespond(withException(new IOException("Connection refused")));

        assertThatThrownBy(client::identity)
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isTrue());
    }

    @Test
    void aDryRunAsksTheAiServiceForTheRequestOnly() throws StepException {
        server.expect(requestTo("http://ai:8000/v1/generate"))
                .andExpect(content().json("""
                    {"useCase": "classify", "input": "hi", "outputKeys": ["category"], "dryRun": true}
                    """))
                .andRespond(withSuccess("""
                    {"outputs": {}, "provider": "ollama", "request": {"promptVersion": "v1", "body": {"model": "m"}}}
                    """, MediaType.APPLICATION_JSON));

        assertThat(client.dryRun("classify", "hi", List.of("category")))
                .containsEntry("promptVersion", "v1")
                .containsKey("body");
        server.verify();
    }

    @Test
    void aRefusedDryRunIsPermanent() {
        server.expect(requestTo("http://ai:8000/v1/generate"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                            {"code": "undeclared_key", "message": "The use case classify does not publish the key x."}
                            """));

        assertThatThrownBy(() -> client.dryRun("classify", "hi", List.of("x")))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isFalse())
                .hasMessageContaining("undeclared_key");
    }
}
