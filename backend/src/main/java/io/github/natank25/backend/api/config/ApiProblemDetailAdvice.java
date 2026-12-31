package io.github.natank25.backend.api.config;

import io.github.natank25.backend.admin.AdminResourceNotFoundException;
import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.common.LocalizedException;
import io.github.natank25.backend.common.LocalizedMessage;
import io.github.natank25.backend.execution.ExecutionNotFoundException;
import io.github.natank25.backend.hooks.WorkflowNotTriggerableException;
import io.github.natank25.backend.notification.NotificationNotFoundException;
import io.github.natank25.backend.workflow.InvalidWorkflowDefinitionException;
import io.github.natank25.backend.workflow.WorkflowNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.context.annotation.Profile;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns the API's errors into RFC 9457 problem details, with a title and a detail in the language of the request
 * (see {@link ApiLocaleConfiguration}). The message files translate Spring's own errors, such as an unknown route,
 * with their {@code problemDetail.*} keys.
 */
@RestControllerAdvice
@Profile("api")
public class ApiProblemDetailAdvice extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiProblemDetailAdvice.class);

    private final MessageSource messages;
    private final LocaleResolver localeResolver;

    public ApiProblemDetailAdvice(MessageSource messages, LocaleResolver localeResolver) {
        this.messages = messages;
        this.localeResolver = localeResolver;
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<Object> handleAuthException(AuthException exception, WebRequest request) {
        return problem(exception, exception.getStatus(), statusTitle(exception.getStatus()), request);
    }

    @ExceptionHandler(InvalidWorkflowDefinitionException.class)
    public ResponseEntity<Object> handleInvalidWorkflow(
            InvalidWorkflowDefinitionException exception, WebRequest request) {
        Locale locale = locale(request);
        String detail = exception.errors().stream()
                .map(error -> error.resolve(messages, locale))
                .collect(Collectors.joining("; "));
        LocalizedMessage title = LocalizedMessage.of("error.title.invalidWorkflow", "Invalid workflow");
        return problem(exception, HttpStatus.BAD_REQUEST, title.resolve(messages, locale), detail, request);
    }

    @ExceptionHandler({
        WorkflowNotFoundException.class,
        ExecutionNotFoundException.class,
        NotificationNotFoundException.class,
        AdminResourceNotFoundException.class
    })
    public ResponseEntity<Object> handleNotFound(LocalizedException exception, WebRequest request) {
        return problem(exception, HttpStatus.NOT_FOUND, statusTitle(HttpStatus.NOT_FOUND), request);
    }

    @ExceptionHandler(WorkflowNotTriggerableException.class)
    public ResponseEntity<Object> handleWorkflowNotTriggerable(
            WorkflowNotTriggerableException exception, WebRequest request) {
        LocalizedMessage title = LocalizedMessage.of("error.title.notTriggerable", "Workflow cannot be started");
        return problem(exception, HttpStatus.CONFLICT, title, request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            @NonNull HttpHeaders headers,
            @NonNull HttpStatusCode status,
            @NonNull WebRequest request) {
        Locale locale = locale(request);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                status,
                LocalizedMessage.of("error.validation.detail", "Request validation failed")
                        .resolve(messages, locale));
        problem.setTitle(LocalizedMessage.of("error.title.validation", "Validation failed")
                .resolve(messages, locale));
        List<Map<String, String>> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> toValidationError(error, locale))
                .toList();
        problem.setProperty("errors", errors);
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return handleExceptionInternal(exception, problem, responseHeaders, status, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpectedException(Exception exception, WebRequest request) {
        log.error("Unexpected API exception", exception);
        Locale locale = locale(request);
        return problem(
                exception,
                HttpStatus.INTERNAL_SERVER_ERROR,
                LocalizedMessage.of("error.title.internal", "Internal server error")
                        .resolve(messages, locale),
                LocalizedMessage.of("error.internal", "An unexpected error occurred")
                        .resolve(messages, locale),
                request);
    }

    private ResponseEntity<Object> problem(
            LocalizedException exception, HttpStatus status, LocalizedMessage title, WebRequest request) {
        Locale locale = locale(request);
        return problem(
                exception,
                status,
                title.resolve(messages, locale),
                exception.localizedMessage().resolve(messages, locale),
                request);
    }

    private ResponseEntity<Object> problem(
            Exception exception, HttpStatus status, String title, String detail, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    /**
     * The language of the request. Asked of the resolver rather than of {@link LocaleContextHolder}, because an error
     * of the security filters, such as a missing token, comes before the DispatcherServlet sets the holder's value.
     */
    private Locale locale(WebRequest request) {
        HttpServletRequest servletRequest = request instanceof NativeWebRequest nativeRequest
                ? nativeRequest.getNativeRequest(HttpServletRequest.class)
                : null;
        return servletRequest == null ? LocaleContextHolder.getLocale() : localeResolver.resolveLocale(servletRequest);
    }

    private static LocalizedMessage statusTitle(HttpStatus status) {
        return LocalizedMessage.of("error.title.status." + status.value(), status.getReasonPhrase());
    }

    // The field error is resolved through the message files, so they can replace the validator's own text. When they
    // have none of its codes, it gives the validator's text, already in the language of the request.
    private Map<String, String> toValidationError(FieldError error, Locale locale) {
        String message;
        try {
            message = messages.getMessage(error, locale);
        } catch (NoSuchMessageException exception) {
            message = LocalizedMessage.of("error.validation.invalidValue", "Invalid value")
                    .resolve(messages, locale);
        }
        return Map.of("field", error.getField(), "message", message);
    }
}
