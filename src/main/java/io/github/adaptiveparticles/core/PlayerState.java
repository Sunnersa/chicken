package io.github.adaptiveparticles.core;

/** Player activity states the system adapts to. */
public enum PlayerState {
    IDLE, WALKING, SPRINTING, JUMPING, FALLING, SWIMMING, CROUCHING, RIDING_BOAT;

    public static final PlayerState[] VALUES = values();

    /** Lower-case key used in the config file. */
    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
