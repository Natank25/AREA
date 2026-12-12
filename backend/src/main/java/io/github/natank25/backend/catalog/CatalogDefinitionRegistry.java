package io.github.natank25.backend.catalog;

import io.github.natank25.backend.catalog.CatalogResponse.CapabilityDefinition;
import io.github.natank25.backend.catalog.CatalogResponse.ParameterDefinition;
import io.github.natank25.backend.catalog.CatalogResponse.ServiceDefinition;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("api")
public class CatalogDefinitionRegistry {

    private final List<ServiceDefinition> services = List.of(
            new ServiceDefinition(
                    "timer",
                    "Timer",
                    "Starts workflows on a schedule.",
                    false,
                    List.of(new CapabilityDefinition(
                            "timer.scheduled",
                            "Scheduled time reached",
                            "Starts the workflow when its configured schedule is reached.",
                            List.of(
                                    parameter("schedule", "Schedule", "string", true, "Schedule expression."),
                                    parameter(
                                            "timezone",
                                            "Time zone",
                                            "string",
                                            false,
                                            "IANA time zone; defaults to UTC.")))),
                    List.of()),
            new ServiceDefinition(
                    "area",
                    "AREA",
                    "Built-in AREA events and notifications.",
                    false,
                    List.of(new CapabilityDefinition(
                            "area.manual",
                            "Manual trigger",
                            "Starts the workflow when a user runs it from AREA.",
                            List.of())),
                    List.of(new CapabilityDefinition(
                            "area.notify",
                            "Send notification",
                            "Sends a notification through AREA.",
                            List.of(parameter("message", "Message", "string", true, "Notification text."))))),
            new ServiceDefinition(
                    "google",
                    "Google",
                    "Google mail integration.",
                    true,
                    List.of(new CapabilityDefinition(
                            "google.mail_received",
                            "Mail received",
                            "Starts the workflow when a matching mail is received.",
                            List.of(
                                    parameter("from", "Sender", "string", false, "Filter by sender address."),
                                    parameter("subject", "Subject", "string", false, "Filter by subject text.")))),
                    List.of(new CapabilityDefinition(
                            "google.send_mail",
                            "Send mail",
                            "Sends a mail through the connected Google account.",
                            List.of(
                                    parameter("to", "Recipient", "string", true, "Recipient email address."),
                                    parameter("subject", "Subject", "string", true, "Mail subject."),
                                    parameter("body", "Body", "string", true, "Mail body."))))));

    private final List<CapabilityDefinition> conditions = List.of(new CapabilityDefinition(
            "condition.compare",
            "Compare values",
            "Evaluates a comparison and selects the true or false workflow branch.",
            List.of(
                    parameter("left", "Left value", "any", true, "Value to compare."),
                    parameter("operator", "Operator", "string", true, "Comparison operator."),
                    parameter("right", "Right value", "any", true, "Value to compare against."))));

    private final List<CapabilityDefinition> loops = List.of();

    public CatalogResponse response(List<CatalogService> enabledServices) {
        Map<String, CatalogService> servicesByKey = enabledServices.stream()
                .filter(service -> service.getDisabledAt() == null)
                .collect(Collectors.toMap(CatalogService::getKey, Function.identity()));

        List<ServiceDefinition> availableServices = services.stream()
                .filter(definition -> servicesByKey.containsKey(definition.key()))
                .map(definition -> withDatabaseOauthSetting(definition, servicesByKey.get(definition.key())))
                .sorted(Comparator.comparing(ServiceDefinition::key))
                .toList();

        return new CatalogResponse(availableServices, conditions, loops);
    }

    private static ServiceDefinition withDatabaseOauthSetting(ServiceDefinition definition, CatalogService service) {
        return new ServiceDefinition(
                definition.key(),
                definition.name(),
                definition.description(),
                service.isRequiresOauth(),
                definition.triggers(),
                definition.reactions());
    }

    private static ParameterDefinition parameter(
            String key, String name, String type, boolean required, String description) {
        return new ParameterDefinition(key, name, type, required, description);
    }
}
