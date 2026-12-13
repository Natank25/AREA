package io.github.natank25.backend.catalog;

import io.github.natank25.backend.catalog.CatalogResponse.ServiceDefinition;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
                    List.of(capability(
                            "timer.every",
                            "Interval elapsed",
                            "Starts the workflow every time the configured interval elapses.",
                            List.of(parameter(
                                    "every",
                                    "Interval",
                                    "string",
                                    true,
                                    "ISO-8601 duration of at least one second, such as PT1H.")))),
                    List.of()),
            new ServiceDefinition(
                    "area",
                    "AREA",
                    "Built-in AREA events and notifications.",
                    false,
                    List.of(capability(
                            "area.manual",
                            "Manual start",
                            "Starts the workflow when a user runs it from AREA.",
                            List.of())),
                    List.of(capability(
                            "area.notify",
                            "Send notification",
                            "Sends a notification to the owner of the workflow.",
                            List.of(
                                    parameter(
                                            "title",
                                            "Title",
                                            "string",
                                            true,
                                            "Notification title; text longer than 200 characters is cut."),
                                    parameter(
                                            "body",
                                            "Body",
                                            "string",
                                            false,
                                            "Notification text; text longer than 4000 characters is cut."))))),
            // Google mail actions and reactions are listed once they are implemented.
            new ServiceDefinition("google", "Google", "Google account connection.", true, List.of(), List.of()));

    private final List<CapabilityDefinition> conditions = List.of(capability(
            "area.contains",
            "Text contains",
            "Selects the true branch when a text contains another text, and the false branch otherwise.",
            List.of(
                    parameter("value", "Text", "string", true, "Text to search, such as an action output."),
                    parameter("contains", "Searched text", "string", true, "Text to look for."),
                    parameter(
                            "ignoreCase",
                            "Ignore case",
                            "boolean",
                            false,
                            "Whether case is ignored; defaults to true."))));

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

    /** The action of {@code key}, whether an administrator disabled its service. */
    public Optional<CapabilityDefinition> action(String key) {
        return find(
                services.stream().flatMap(service -> service.actions().stream()).toList(), key);
    }

    /** The reaction of {@code key}, whether an administrator disabled its service. */
    public Optional<CapabilityDefinition> reaction(String key) {
        return find(
                services.stream()
                        .flatMap(service -> service.reactions().stream())
                        .toList(),
                key);
    }

    public Optional<CapabilityDefinition> condition(String key) {
        return find(conditions, key);
    }

    private static Optional<CapabilityDefinition> find(List<CapabilityDefinition> capabilities, String key) {
        return capabilities.stream()
                .filter(capability -> capability.key().equals(key))
                .findFirst();
    }

    private static ServiceDefinition withDatabaseOauthSetting(ServiceDefinition definition, CatalogService service) {
        return new ServiceDefinition(
                definition.key(),
                definition.name(),
                definition.description(),
                service.isRequiresOauth(),
                definition.actions(),
                definition.reactions());
    }

    private static CapabilityDefinition capability(
            String key, String name, String description, List<ParameterDefinition> parameters) {
        return new CapabilityDefinition(key, name, description, parameters, List.of());
    }

    private static ParameterDefinition parameter(
            String key, String name, String type, boolean required, String description) {
        return new ParameterDefinition(key, name, type, required, description);
    }
}
