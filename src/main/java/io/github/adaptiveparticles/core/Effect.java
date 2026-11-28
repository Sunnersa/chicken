package io.github.adaptiveparticles.core;

/** Individually switchable effects, stored as a bit mask in {@link ParticleConfig#effects}. */
public final class Effect {
    private Effect() {}

    /** Arm/leg swing while walking, kicking and stroking while swimming, rowing in a boat. */
    public static final int LIMB_ANIMATION = 1;
    /** Body lean, crouch, swim pitch, seated pose, falling pose. */
    public static final int STATE_POSES = 1 << 1;
    /** Breathing pulse, idle bobbing and per-particle wobble. */
    public static final int IDLE_BREATHING = 1 << 2;
    /** Particles lag slightly behind fast movement. */
    public static final int MOTION_TRAIL = 1 << 3;
    /** Particles arc around the player while morphing between formations. */
    public static final int MORPH_SWIRL = 1 << 4;
    /** Head follows the camera yaw/pitch. */
    public static final int HEAD_TRACKING = 1 << 5;

    public static final int ALL = 0b111111;

    public static final String[] NAMES = {
        "limb_animation", "state_poses", "idle_breathing", "motion_trail", "morph_swirl", "head_tracking"
    };

    public static boolean has(int mask, int bit) {
        return (mask & bit) != 0;
    }
}
