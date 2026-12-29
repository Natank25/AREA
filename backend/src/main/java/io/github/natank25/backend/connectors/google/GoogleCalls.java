package io.github.natank25.backend.connectors.google;

import io.github.natank25.backend.connectors.StepException;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

/** Runs a call to a Google API and maps its failures to a StepException. */
final class GoogleCalls {

    private GoogleCalls() {}

    static <T> T call(Supplier<T> request) throws StepException {
        try {
            return request.get();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
                throw StepException.retryable("Google is rate limiting the requests", e);
            }
            throw StepException.permanent(
                    "Google refused the request: " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw StepException.retryable("Google is not reachable", e);
        }
    }
}
