package io.github.natank25.backend.connectors;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The keys that one node publishes, and that a later node can read with {@code {{ nodeKey.key }}}.
 *
 * <p>By default, a node publishes the outputs that its type declares. A type that has the parameter {@value
 * #PARAMETER} lets each node choose its keys among these outputs: the node declares them in its config, as a
 * comma-separated list. A type with dynamic outputs, such as the manual start, can publish any key.
 */
public final class PublishedKeys {

    /** The parameter where a node declares its keys. */
    public static final String PARAMETER = "outputs";

    private PublishedKeys() {}

    /** The keys of the node, or empty when its type has dynamic outputs and any key is possible. */
    public static Optional<Set<String>> of(CapabilityDefinition type, Map<String, Object> config) {
        if (type.dynamicOutputs()) {
            return Optional.empty();
        }
        return Optional.of(new LinkedHashSet<>(declared(type, config)));
    }

    /** The keys that the node declares, or all the outputs of its type when it declares none. */
    public static List<String> declared(CapabilityDefinition type, Map<String, Object> config) {
        Object value = acceptsDeclaration(type) ? config.get(PARAMETER) : null;
        List<String> keys = value == null
                ? List.of()
                : Arrays.stream(value.toString().split(","))
                        .map(String::strip)
                        .filter(key -> !key.isEmpty())
                        .distinct()
                        .toList();
        return keys.isEmpty() ? outputs(type) : keys;
    }

    /** The declared keys that the type does not publish. A node with one of them is refused when it is saved. */
    public static List<String> unknown(CapabilityDefinition type, Map<String, Object> config) {
        List<String> outputs = outputs(type);
        return declared(type, config).stream()
                .filter(key -> !outputs.contains(key))
                .toList();
    }

    private static boolean acceptsDeclaration(CapabilityDefinition type) {
        return type.parameters().stream().anyMatch(parameter -> parameter.key().equals(PARAMETER));
    }

    private static List<String> outputs(CapabilityDefinition type) {
        return type.outputs().stream().map(OutputDefinition::key).toList();
    }
}
