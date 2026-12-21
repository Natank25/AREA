package io.github.natank25.backend.catalog;

import io.github.natank25.backend.catalog.CatalogResponse.ServiceDefinition;
import io.github.natank25.backend.connectors.Capability;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.ConditionRunner;
import io.github.natank25.backend.connectors.ConnectorService;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.TriggerCapability;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * The catalog, built from the connector beans: every {@link ConnectorService} is a service, and every
 * trigger, reaction and condition bean is a capability of the service named before the first dot of its
 * {@code type_key}. The application does not start when a {@code type_key} is malformed, names an unknown
 * service or is declared twice.
 */
@Component
@Profile("api")
public class CatalogDefinitionRegistry {

    private static final Pattern TYPE_KEY = Pattern.compile("^[a-z][a-z0-9_]*\\.[a-z0-9_.]+$");

    /** The output the engine records for every condition: the branch it selected. */
    static final OutputDefinition CONDITION_RESULT =
            new OutputDefinition("result", "Result", "boolean", "Whether the true branch was selected.");

    private final List<ServiceDefinition> services;

    private final Map<String, CapabilityDefinition> actions;

    private final Map<String, CapabilityDefinition> reactions;

    private final Map<String, CapabilityDefinition> conditions;

    public CatalogDefinitionRegistry(
            ObjectProvider<ConnectorService> services,
            ObjectProvider<TriggerCapability> triggers,
            ObjectProvider<ReactionRunner> reactions,
            ObjectProvider<ConditionRunner> conditions) {
        Map<String, ConnectorService> servicesByKey = services.orderedStream()
                .collect(Collectors.toUnmodifiableMap(ConnectorService::key, Function.identity()));
        Set<String> serviceKeys = servicesByKey.keySet();
        this.actions = definitions("action", triggers.orderedStream(), serviceKeys, UnaryOperator.identity());
        this.reactions = definitions("reaction", reactions.orderedStream(), serviceKeys, UnaryOperator.identity());
        this.conditions = definitions(
                "condition", conditions.orderedStream(), serviceKeys, CatalogDefinitionRegistry::withResult);
        this.services = servicesByKey.values().stream()
                .sorted(Comparator.comparing(ConnectorService::key))
                .map(service -> new ServiceDefinition(
                        service.key(),
                        service.name(),
                        service.description(),
                        false,
                        ofService(service.key(), this.actions),
                        ofService(service.key(), this.reactions)))
                .toList();
    }

    /**
     * The catalog for the services enabled in the database: their actions and reactions, and the
     * conditions they provide. {@code requiresOauth} comes from the database row.
     */
    public CatalogResponse response(List<CatalogService> enabledServices) {
        Map<String, CatalogService> servicesByKey = enabledServices.stream()
                .filter(service -> service.getDisabledAt() == null)
                .collect(Collectors.toMap(CatalogService::getKey, Function.identity()));

        List<ServiceDefinition> availableServices = services.stream()
                .filter(definition -> servicesByKey.containsKey(definition.key()))
                .map(definition -> withDatabaseOauthSetting(definition, servicesByKey.get(definition.key())))
                .toList();
        List<CapabilityDefinition> availableConditions = conditions.values().stream()
                .filter(condition -> servicesByKey.containsKey(serviceOf(condition.key())))
                .toList();

        return new CatalogResponse(availableServices, availableConditions, List.of());
    }

    /** The action of {@code key}, whether an administrator disabled its service. */
    public Optional<CapabilityDefinition> action(String key) {
        return Optional.ofNullable(actions.get(key));
    }

    /** The reaction of {@code key}, whether an administrator disabled its service. */
    public Optional<CapabilityDefinition> reaction(String key) {
        return Optional.ofNullable(reactions.get(key));
    }

    /** The condition of {@code key}, whether an administrator disabled its service. */
    public Optional<CapabilityDefinition> condition(String key) {
        return Optional.ofNullable(conditions.get(key));
    }

    /**
     * The definitions of {@code beans}, sorted by key and passed through {@code complete}, after checking
     * their keys. Sorted so the catalog lists them in a stable order.
     */
    private static Map<String, CapabilityDefinition> definitions(
            String kind,
            Stream<? extends Capability> beans,
            Set<String> services,
            UnaryOperator<CapabilityDefinition> complete) {
        Map<String, CapabilityDefinition> definitions = new LinkedHashMap<>();
        beans.sorted(Comparator.comparing(Capability::typeKey)).forEach(bean -> {
            String typeKey = bean.typeKey();
            if (typeKey == null || !TYPE_KEY.matcher(typeKey).matches()) {
                throw new IllegalStateException("The " + kind + " type " + typeKey + " of "
                        + bean.getClass().getName() + " is not of the form service.capability");
            }
            if (!services.contains(serviceOf(typeKey))) {
                throw new IllegalStateException(
                        "The " + kind + " type " + typeKey + " names unknown service " + serviceOf(typeKey));
            }
            CapabilityDefinition definition = bean.definition();
            if (definition == null || !typeKey.equals(definition.key())) {
                throw new IllegalStateException("The definition of " + kind + " type " + typeKey + " has another key");
            }
            CapabilityDefinition catalogDefinition =
                    withCatalogMetadata(complete.apply(definition), serviceOf(typeKey), kind);
            if (definitions.putIfAbsent(typeKey, catalogDefinition) != null) {
                throw new IllegalStateException("The " + kind + " type " + typeKey + " is declared twice");
            }
        });
        return Collections.unmodifiableMap(definitions);
    }

    private static List<CapabilityDefinition> ofService(
            String service, Map<String, CapabilityDefinition> capabilities) {
        return capabilities.values().stream()
                .filter(capability -> serviceOf(capability.key()).equals(service))
                .toList();
    }

    private static String serviceOf(String typeKey) {
        return typeKey.substring(0, typeKey.indexOf('.'));
    }

    /** Adds the {@code result} the engine records for a condition to its declared outputs. */
    private static CapabilityDefinition withResult(CapabilityDefinition condition) {
        List<OutputDefinition> outputs = new ArrayList<>(condition.outputs());
        outputs.removeIf(output -> output.key().equals(CONDITION_RESULT.key()));
        outputs.addFirst(CONDITION_RESULT);
        return new CapabilityDefinition(
                condition.key(),
                condition.name(),
                condition.description(),
                condition.parameters(),
                outputs,
                condition.dynamicOutputs(),
                condition.category(),
                condition.type(),
                condition.tags());
    }

    private static CapabilityDefinition withCatalogMetadata(
            CapabilityDefinition definition, String category, String type) {
        return new CapabilityDefinition(
                definition.key(),
                definition.name(),
                definition.description(),
                definition.parameters(),
                definition.outputs(),
                definition.dynamicOutputs(),
                category,
                type,
                definition.tags());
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
}
