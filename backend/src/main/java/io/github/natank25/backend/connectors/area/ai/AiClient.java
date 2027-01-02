/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiClient
 */

package io.github.natank25.backend.connectors.area.ai;

import io.github.natank25.backend.connectors.StepException;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls {@code POST /v1/generate} of the internal AI service. The contract is {@code ai/openapi.yaml}.
 *
 * <p>A refused request (status 4xx) is a permanent failure: the same input fails again. An unavailable provider
 * (status 5xx) or an AI service that cannot be reached is retryable, except {@code invalid_output}: the model gives
 * the same answer again. The input text is never put in an error
 * message, because it can hold personal data.
 */
@Component
public class AiClient {

    private final RestClient restClient;

    /** The builder bean is shared: clone it before changing it. It already sets the connect and read timeouts. */
    public AiClient(AiProperties properties, RestClient.Builder http) {
        this.restClient = http.clone().baseUrl(properties.getUrl()).build();
    }

    /**
     * Runs one use case and gives one value for each key of {@code outputKeys}.
     *
     * @throws StepException retryable when the AI service or its provider is unavailable; permanent otherwise
     */
    public Map<String, String> generate(String useCase, String input, List<String> outputKeys) throws StepException {
        return outputs(send(useCase, input, outputKeys, false), outputKeys);
    }

    /**
     * What the provider would receive for this work, from a dry run of the AI service. The AI service checks the
     * request in the same way, but it calls no model.
     *
     * @throws StepException retryable when the AI service cannot be reached; permanent when it refuses the request
     */
    public Map<String, Object> dryRun(String useCase, String input, List<String> outputKeys) throws StepException {
        Outcome outcome = send(useCase, input, outputKeys, true);
        failOnError(outcome);
        if (outcome.answer() == null || outcome.answer().request() == null) {
            throw StepException.permanent("The AI service did not give the request of the dry run");
        }
        return Map.copyOf(outcome.answer().request());
    }

    private Outcome send(String useCase, String input, List<String> outputKeys, boolean dryRun) throws StepException {
        try {
            return restClient
                    .post()
                    .uri("/v1/generate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new GenerateRequest(useCase, input, outputKeys, dryRun))
                    .exchange((request, response) -> outcome(response));
        } catch (ResourceAccessException exception) {
            throw StepException.retryable("The AI service cannot be reached", exception);
        } catch (RestClientException exception) {
            throw StepException.permanent("The AI service sent an answer that cannot be read");
        }
    }

    /**
     * Who answers: the provider, and for a real model the model and the prompt version, from {@code GET /v1/health}.
     * The cache puts it in its key, so a new model or prompt does not reuse old answers.
     *
     * @throws StepException retryable when the AI service cannot be reached
     */
    public String identity() throws StepException {
        Map<String, Object> health;
        try {
            health = restClient.get().uri("/v1/health").retrieve().body(HEALTH);
        } catch (RestClientException exception) {
            throw StepException.retryable("The AI service cannot be reached", exception);
        }
        if (health == null || health.get("provider") == null) {
            throw new StepException("The AI service did not say which provider it uses", true);
        }
        // Every field except the status, in a fixed order. A new field in the health answer changes the identity.
        Map<String, Object> identity = new TreeMap<>(health);
        identity.remove("status");
        return identity.toString();
    }

    private static Map<String, String> outputs(Outcome outcome, List<String> outputKeys) throws StepException {
        failOnError(outcome);
        Map<String, String> outputs =
                outcome.answer() == null ? null : outcome.answer().outputs();
        if (outputs == null || !outputs.keySet().containsAll(outputKeys)) {
            throw StepException.permanent("The AI service did not give every declared key");
        }
        return Map.copyOf(outputs);
    }

    /** Turns an error of the contract into a step failure: permanent for a 4xx, retryable for most 5xx. */
    private static void failOnError(Outcome outcome) throws StepException {
        if (outcome.error() != null) {
            String reason = "The AI service refused the request: "
                    + outcome.error().code() + ": " + outcome.error().message();
            if (outcome.status() >= 500
                    && !"invalid_output".equals(outcome.error().code())) {
                throw new StepException(reason, true);
            }
            throw StepException.permanent(reason);
        }
    }

    /** Reads the answer: the outputs for a success, the error of the contract for a failure. */
    private static Outcome outcome(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response)
            throws IOException {
        int status = response.getStatusCode().value();
        if (response.getStatusCode().is2xxSuccessful()) {
            return new Outcome(status, response.bodyTo(GenerateResponse.class), null);
        }
        return new Outcome(status, null, readError(response, status));
    }

    /** The error of the contract, or a general error when the body does not have its shape. */
    private static ErrorBody readError(
            RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response, int status) {
        try {
            ErrorBody error = response.bodyTo(ErrorBody.class);
            if (error != null && error.code() != null) {
                return error;
            }
        } catch (RestClientException exception) {
            // The body is not the error of the contract: use the status alone.
        }
        return new ErrorBody("unknown_error", "status " + status);
    }

    private static final ParameterizedTypeReference<Map<String, Object>> HEALTH = new ParameterizedTypeReference<>() {};

    record GenerateRequest(String useCase, String input, List<String> outputKeys, boolean dryRun) {}

    record GenerateResponse(Map<String, String> outputs, String provider, Map<String, Object> request) {}

    record ErrorBody(String code, String message) {}

    private record Outcome(int status, GenerateResponse answer, ErrorBody error) {}
}
