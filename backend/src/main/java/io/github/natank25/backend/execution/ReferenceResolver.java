package io.github.natank25.backend.execution;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.json.JsonMapper;

/**
 * Replaces {@code {{ nodeKey.path.to.field }}} references in a node configuration with the outputs of
 * earlier steps. Substitution only copies data: nothing is evaluated, and text that a value brings in
 * is never scanned again.
 *
 * <ul>
 *   <li>A string that is a single reference takes the value as it is, keeping its JSON type.
 *   <li>A reference inside a longer text is converted to text; objects and arrays become JSON.
 *   <li>A reference with no value, including {@code null}, throws {@link MissingReferenceException}.
 * </ul>
 */
public final class ReferenceResolver {

    private static final Pattern REFERENCE =
            Pattern.compile("\\{\\{\\s*([A-Za-z][A-Za-z0-9_]{0,63}(?:\\.[A-Za-z0-9_]+)*)\\s*}}");

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ReferenceResolver() {}

    /**
     * Returns a copy of {@code config} with its references replaced.
     *
     * @param outputs the output of each step that already ran, by node key
     */
    public static Map<String, Object> resolve(Map<String, Object> config, Map<String, Map<String, Object>> outputs)
            throws MissingReferenceException {
        Map<String, Object> resolved = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : config.entrySet()) {
            resolved.put(entry.getKey(), resolveValue(entry.getValue(), outputs));
        }
        return resolved;
    }

    @SuppressWarnings("unchecked")
    private static Object resolveValue(Object value, Map<String, Map<String, Object>> outputs)
            throws MissingReferenceException {
        if (value instanceof String text) {
            return resolveText(text, outputs);
        }
        if (value instanceof Map<?, ?> map) {
            return resolve((Map<String, Object>) map, outputs);
        }
        if (value instanceof List<?> list) {
            List<Object> resolved = new ArrayList<>(list.size());
            for (Object item : list) {
                resolved.add(resolveValue(item, outputs));
            }
            return resolved;
        }
        return value;
    }

    private static Object resolveText(String text, Map<String, Map<String, Object>> outputs)
            throws MissingReferenceException {
        Matcher matcher = REFERENCE.matcher(text);
        if (matcher.matches()) {
            return copyOf(lookup(matcher.group(), matcher.group(1), outputs));
        }
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            Object value = lookup(matcher.group(), matcher.group(1), outputs);
            matcher.appendReplacement(result, Matcher.quoteReplacement(asText(value)));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static Object lookup(String reference, String path, Map<String, Map<String, Object>> outputs)
            throws MissingReferenceException {
        String[] parts = path.split("\\.");
        Object current = outputs.get(parts[0]);
        for (int i = 1; i < parts.length && current != null; i++) {
            current = child(current, parts[i]);
        }
        if (current == null) {
            throw new MissingReferenceException(reference);
        }
        return current;
    }

    /**
     * A deep copy of a map or list taken from an earlier step's output, so the step that receives it
     * cannot change what other steps read. Other values are immutable and returned as they are.
     */
    private static Object copyOf(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<Object, Object> copy = new LinkedHashMap<>();
            map.forEach((key, item) -> copy.put(key, copyOf(item)));
            return copy;
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>(list.size());
            list.forEach(item -> copy.add(copyOf(item)));
            return copy;
        }
        return value;
    }

    private static Object child(Object parent, String name) {
        if (parent instanceof Map<?, ?> map) {
            return map.get(name);
        }
        if (parent instanceof List<?> list && name.chars().allMatch(Character::isDigit)) {
            int index = Integer.parseInt(name);
            return index < list.size() ? list.get(index) : null;
        }
        return null;
    }

    private static String asText(Object value) {
        if (value instanceof Map<?, ?> || value instanceof List<?>) {
            return JSON.writeValueAsString(value);
        }
        return value.toString();
    }
}
