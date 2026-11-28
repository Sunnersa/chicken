package io.github.adaptiveparticles.core;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;

/**
 * All user-facing settings. Fields are public and mutable so a config screen can edit them directly;
 * the running {@link AdaptiveParticleSystem} detects changes by itself every frame.
 * Call {@link #sanitize()} after editing to clamp values into their valid ranges.
 */
public final class ParticleConfig {
    public static final int MIN_PARTICLES = 24;

    public boolean enabled = true;
    /** Multiplier on {@link #baseParticles}. */
    public float density = 1.0f;
    /** Multiplier on how stiffly particles follow their targets. */
    public float speed = 1.0f;
    /** Edge length of one particle cube in blocks. */
    public float particleSize = 0.055f;
    /** "auto" (choose per player state) or a registered formation id. */
    public String formation = "auto";
    /** Multiplier on limb/idle animation and morph speed. */
    public float animationSpeed = 1.0f;
    /** Seconds of lag applied to fast movement (needs {@link Effect#MOTION_TRAIL}). */
    public float trailLength = 0.12f;
    public float cubeSize = 1.0f;
    public float sphereRadius = 1.1f;
    public int baseParticles = 900;
    public int maxParticles = 4096;
    public ColorMode colorMode = ColorMode.TEXTURE;
    public int primaryColor = 0xFFFFAA33;
    public int secondaryColor = 0xFF33AAFF;
    public int effects = Effect.ALL;
    /** Formation used for each {@link PlayerState} when {@link #formation} is "auto". */
    public final String[] stateFormation = new String[PlayerState.VALUES.length];

    public ParticleConfig() {
        resetStateFormations();
    }

    public void resetStateFormations() {
        Arrays.fill(stateFormation, "human");
        stateFormation[PlayerState.SWIMMING.ordinal()] = "boat";
    }

    public void setEffect(int effectBit, boolean on) {
        effects = on ? (effects | effectBit) : (effects & ~effectBit);
    }

    /** Number of particles for a given level of detail (1 = full, lower for distant players). */
    public int particleCountFor(float detail, int capacity) {
        int n = Math.round(baseParticles * density * detail);
        return Math.max(MIN_PARTICLES, Math.min(Math.min(n, maxParticles), capacity));
    }

    /** Clamps every field into its valid range and normalises ids. */
    public void sanitize() {
        density = clamp(density, 0.05f, 4f);
        speed = clamp(speed, 0.2f, 3f);
        particleSize = clamp(particleSize, 0.01f, 0.3f);
        animationSpeed = clamp(animationSpeed, 0.1f, 3f);
        trailLength = clamp(trailLength, 0f, 0.5f);
        cubeSize = clamp(cubeSize, 0.25f, 4f);
        sphereRadius = clamp(sphereRadius, 0.25f, 4f);
        baseParticles = Math.max(MIN_PARTICLES, Math.min(baseParticles, 16384));
        maxParticles = Math.max(MIN_PARTICLES, Math.min(maxParticles, 16384));
        effects &= Effect.ALL;
        if (colorMode == null) colorMode = ColorMode.TEXTURE;
        formation = normId(formation, "auto");
        for (int i = 0; i < stateFormation.length; i++) stateFormation[i] = normId(stateFormation[i], "human");
    }

    private static String normId(String s, String def) {
        if (s == null) return def;
        s = s.trim().toLowerCase(Locale.ROOT);
        return s.isEmpty() ? def : s;
    }

    private static float clamp(float v, float lo, float hi) {
        if (Float.isNaN(v)) return lo;
        return v < lo ? lo : Math.min(v, hi);
    }

    // ---------------------------------------------------------------- persistence

    /** Reads a {@code key=value} properties file. Unknown or invalid entries keep their defaults. */
    public static ParticleConfig load(Reader reader) throws IOException {
        Properties p = new Properties();
        p.load(reader);
        ParticleConfig c = new ParticleConfig();
        c.enabled = bool(p, "enabled", c.enabled);
        c.density = flt(p, "density", c.density);
        c.speed = flt(p, "speed", c.speed);
        c.particleSize = flt(p, "particleSize", c.particleSize);
        c.animationSpeed = flt(p, "animationSpeed", c.animationSpeed);
        c.trailLength = flt(p, "trailLength", c.trailLength);
        c.cubeSize = flt(p, "cubeSize", c.cubeSize);
        c.sphereRadius = flt(p, "sphereRadius", c.sphereRadius);
        c.baseParticles = (int) flt(p, "baseParticles", c.baseParticles);
        c.maxParticles = (int) flt(p, "maxParticles", c.maxParticles);
        c.formation = p.getProperty("formation", c.formation);
        String cm = p.getProperty("colorMode");
        if (cm != null) {
            try {
                c.colorMode = ColorMode.valueOf(cm.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // keep default
            }
        }
        c.primaryColor = color(p, "primaryColor", c.primaryColor);
        c.secondaryColor = color(p, "secondaryColor", c.secondaryColor);
        for (int i = 0; i < Effect.NAMES.length; i++) {
            c.setEffect(1 << i, bool(p, "effect." + Effect.NAMES[i], true));
        }
        for (PlayerState s : PlayerState.VALUES) {
            c.stateFormation[s.ordinal()] = p.getProperty("state." + s.key(), c.stateFormation[s.ordinal()]);
        }
        c.sanitize();
        return c;
    }

    public void save(Writer w) throws IOException {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("# Adaptive Player Particles configuration\n");
        sb.append("# formation: auto | human | cube | sphere | boat | swarm | <custom id>\n");
        sb.append("# colorMode: TEXTURE | SOLID | GRADIENT   (colors are #AARRGGBB)\n");
        sb.append("enabled=").append(enabled).append('\n');
        sb.append("density=").append(f(density)).append('\n');
        sb.append("speed=").append(f(speed)).append('\n');
        sb.append("particleSize=").append(f(particleSize)).append('\n');
        sb.append("animationSpeed=").append(f(animationSpeed)).append('\n');
        sb.append("trailLength=").append(f(trailLength)).append('\n');
        sb.append("cubeSize=").append(f(cubeSize)).append('\n');
        sb.append("sphereRadius=").append(f(sphereRadius)).append('\n');
        sb.append("baseParticles=").append(baseParticles).append('\n');
        sb.append("maxParticles=").append(maxParticles).append('\n');
        sb.append("formation=").append(formation).append('\n');
        sb.append("colorMode=").append(colorMode.name()).append('\n');
        sb.append("primaryColor=").append(hex(primaryColor)).append('\n');
        sb.append("secondaryColor=").append(hex(secondaryColor)).append('\n');
        for (int i = 0; i < Effect.NAMES.length; i++) {
            sb.append("effect.").append(Effect.NAMES[i]).append('=').append(Effect.has(effects, 1 << i)).append('\n');
        }
        for (PlayerState s : PlayerState.VALUES) {
            sb.append("state.").append(s.key()).append('=').append(stateFormation[s.ordinal()]).append('\n');
        }
        w.write(sb.toString());
    }

    private static String f(float v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    private static String hex(int argb) {
        return String.format(Locale.ROOT, "#%08X", argb);
    }

    private static boolean bool(Properties p, String k, boolean d) {
        String v = p.getProperty(k);
        return v == null ? d : Boolean.parseBoolean(v.trim());
    }

    private static float flt(Properties p, String k, float d) {
        String v = p.getProperty(k);
        if (v == null) return d;
        try {
            return Float.parseFloat(v.trim());
        } catch (NumberFormatException e) {
            return d;
        }
    }

    private static int color(Properties p, String k, int d) {
        String v = p.getProperty(k);
        if (v == null) return d;
        v = v.trim();
        if (v.startsWith("#")) v = v.substring(1);
        else if (v.startsWith("0x") || v.startsWith("0X")) v = v.substring(2);
        try {
            long n = Long.parseLong(v, 16);
            if (v.length() <= 6) n |= 0xFF000000L;
            return (int) n;
        } catch (NumberFormatException e) {
            return d;
        }
    }
}
