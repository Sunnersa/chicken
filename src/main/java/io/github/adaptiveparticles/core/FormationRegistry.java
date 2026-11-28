package io.github.adaptiveparticles.core;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/** Id to generator lookup. Built-ins are registered here; mods can add their own with {@link #register}. */
public final class FormationRegistry {
    private static final Map<String, FormationGenerator> MAP = new ConcurrentHashMap<>();
    public static final String DEFAULT_ID = "human";

    static {
        register(new HumanFormation());
        register(new CubeFormation());
        register(new SphereFormation());
        register(new SwarmFormation());
        register(new BoatFormation());
    }

    private FormationRegistry() {}

    /** Registers (or replaces) a formation. The id must be non-empty lower-case [a-z0-9_.-]. */
    public static void register(FormationGenerator generator) {
        String id = generator.id();
        if (id == null || !id.matches("[a-z0-9_.-]{1,32}")) {
            throw new IllegalArgumentException("invalid formation id: " + id);
        }
        MAP.put(id, generator);
        FormationCache.clear();
    }

    /** Returns the generator for {@code id}, or null if unknown. */
    public static FormationGenerator get(String id) {
        return id == null ? null : MAP.get(id.toLowerCase(Locale.ROOT));
    }

    /** Returns the generator for {@code id}, falling back to the human formation. */
    public static FormationGenerator getOrDefault(String id) {
        FormationGenerator g = get(id);
        return g != null ? g : MAP.get(DEFAULT_ID);
    }

    public static String[] ids() {
        return new TreeMap<>(MAP).keySet().toArray(new String[0]);
    }
}
