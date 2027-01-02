package io.github.natank25.backend.workflow;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The {@code {{ nodeKey.path.to.field }}} references a node configuration may contain, which the engine
 * replaces with the outputs of earlier steps.
 */
public final class References {

    /** One reference; group 1 is its path, whose first part is the key of the node it reads. */
    public static final Pattern PATTERN =
            Pattern.compile("\\{\\{\\s*([A-Za-z][A-Za-z0-9_]{0,63}(?:\\.[A-Za-z0-9_]+)*)\\s*}}");

    private References() {}

    /** Whether {@code text} is exactly one reference, which takes the referenced value with its JSON type. */
    public static boolean isSingleReference(String text) {
        return PATTERN.matcher(text).matches();
    }

    /** The keys of the nodes that {@code config} reads, in nested maps and lists included. */
    public static Set<String> nodeKeys(Map<String, Object> config) {
        Set<String> keys = new LinkedHashSet<>();
        collect(config, keys);
        return keys;
    }

    /** The full paths that {@code config} reads, such as {@code classify.category}, in nested maps and lists. */
    public static Set<String> paths(Map<String, Object> config) {
        Set<String> paths = new LinkedHashSet<>();
        collectPaths(config, paths);
        return paths;
    }

    private static void collectPaths(Object value, Set<String> paths) {
        switch (value) {
            case String text -> {
                Matcher matcher = PATTERN.matcher(text);
                while (matcher.find()) {
                    paths.add(matcher.group(1));
                }
            }
            case Map<?, ?> map -> map.values().forEach(item -> collectPaths(item, paths));
            case List<?> list -> list.forEach(item -> collectPaths(item, paths));
            case null, default -> {}
        }
    }

    private static void collect(Object value, Set<String> keys) {
        switch (value) {
            case String text -> {
                Matcher matcher = PATTERN.matcher(text);
                while (matcher.find()) {
                    String path = matcher.group(1);
                    int dot = path.indexOf('.');
                    keys.add(dot < 0 ? path : path.substring(0, dot));
                }
            }
            case Map<?, ?> map -> map.values().forEach(item -> collect(item, keys));
            case List<?> list -> list.forEach(item -> collect(item, keys));
            case null, default -> {}
        }
    }
}
