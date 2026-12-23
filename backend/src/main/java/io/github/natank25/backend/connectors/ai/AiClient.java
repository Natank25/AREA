/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiClient
 */

package io.github.natank25.backend.connectors.ai;

import io.github.natank25.backend.connectors.StepException;
import java.io.IOException;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls {@code POST /v1/generate} of the internal AI service. The contract is {@code ai/openapi.yaml}.
 *
 * <p>A refused request (status 4xx) is a permanent failure: the same input fails again. An unavailable provider
 * (status 5xx) or an AI service that cannot be reached is retryable. The input text is never put in an error
 * message, because it can hold personal data.
 */
@Component
public class AiClient {

    private final RestClient restClient;

    /** Spring uses this constructor. The other one is for the tests. */
    @Autowired
    public AiClient(AiProperties properties) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(properties.getConnectTimeout())
                .build());
        requestFactory.setReadTimeout(properties.getReadTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(properties.getUrl())
                .requestFactory(requestFactory)
                .build();
    }

    /** For tests: a client that sends its requests to a fake server. */
    AiClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * Runs one use case and gives one value for each key of {@code outputKeys}.
     *
     * @throws StepException retryable when the AI service or its provider is unavailable; permanent otherwise
     */
    public Map<String, String> generate(String useCase, String input, List<String> outputKeys) throws StepException {
        Outcome outcome;
        try {
            outcome = restClient
                    .post()
                    .uri("/v1/generate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new GenerateRequest(useCase, input, outputKeys, false))
                    .exchange((request, response) -> outcome(response));
        } catch (ResourceAccessException exception) {
            throw StepException.retryable("The AI service cannot be reached", exception);
        } catch (RestClientException exception) {
            throw StepException.permanent("The AI service sent an answer that cannot be read");
        }
        return outputs(outcome, outputKeys);
    }

    private static Map<String, String> outputs(Outcome outcome, List<String> outputKeys) throws StepException {
        if (outcome.error() != null) {
            String reason = "The AI service refused the request: "
                    + outcome.error().code() + ": " + outcome.error().message();
            if (outcome.status() >= 500) {
                throw new StepException(reason, true);
            }
            throw StepException.permanent(reason);
        }
        Map<String, String> outputs =
                outcome.answer() == null ? null : outcome.answer().outputs();
        if (outputs == null || !outputs.keySet().containsAll(outputKeys)) {
            throw StepException.permanent("The AI service did not give every declared key");
        }
        return Map.copyOf(outputs);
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

    record GenerateRequest(String useCase, String input, List<String> outputKeys, boolean dryRun) {}

    record GenerateResponse(Map<String, String> outputs, String provider, Map<String, Object> request) {}

    record ErrorBody(String code, String message) {}

    private record Outcome(int status, GenerateResponse answer, ErrorBody error) {}
}
