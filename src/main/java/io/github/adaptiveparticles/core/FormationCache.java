package io.github.adaptiveparticles.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Shares generated {@link FormationPoints} between all particle systems (every player with the same
 * formation, count and parameters reuses one read-only instance).
 */
final class FormationCache {
    private static final int MAX_ENTRIES = 96;

    private static final Map<String, FormationPoints> CACHE = new LinkedHashMap<String, FormationPoints>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, FormationPoints> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    private FormationCache() {}

    static synchronized FormationPoints get(FormationGenerator gen, int count, FormationParams params) {
        String key = gen.id() + '|' + count + '|' + params.key();
        FormationPoints p = CACHE.get(key);
        if (p == null) {
            p = new FormationPoints();
            gen.generate(count, params, p);
            if (p.count != count) {
                throw new IllegalStateException("formation '" + gen.id() + "' produced " + p.count + " points, expected " + count);
            }
            p.finish();
            CACHE.put(key, p);
        }
        return p;
    }

    static synchronized void clear() {
        CACHE.clear();
    }
}
