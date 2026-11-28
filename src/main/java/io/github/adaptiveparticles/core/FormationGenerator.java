package io.github.adaptiveparticles.core;

/**
 * A particle formation. Implement this and register it with {@link FormationRegistry#register} to add
 * a custom formation; it then becomes selectable by id in the config.
 *
 * <p>Contract: {@link #generate} must call {@code out.resize(count)} and fill exactly {@code count}
 * points in the player-local frame (x = left, y = up from the feet, z = forward, blocks). It must be
 * deterministic: the same arguments must give the same points, because results are cached and shared.
 */
public interface FormationGenerator {
    /** Lower-case unique id, e.g. "human". */
    String id();

    void generate(int count, FormationParams params, FormationPoints out);

    /** True if points carry body-part ids and should be posed (swing, lean, sit...). */
    default boolean articulated() {
        return false;
    }

    /** Rotation about the Y axis in radians per second. */
    default float spinRate() {
        return 0f;
    }

    /** Amplitude in blocks of idle wobble per particle. */
    default float looseness() {
        return 0.015f;
    }

    /** 0..1 how strongly particles lag behind movement (needs the motion trail effect). */
    default float trailFactor() {
        return 0.5f;
    }
}
