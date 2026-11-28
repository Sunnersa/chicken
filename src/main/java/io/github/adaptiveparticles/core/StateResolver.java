package io.github.adaptiveparticles.core;

/** Maps a {@link PlayerSnapshot} to a {@link PlayerState}. Pure and allocation-free. */
public final class StateResolver {
    private StateResolver() {}

    /** Vertical speed (blocks/s) below which an airborne player counts as falling. */
    public static final float FALL_SPEED = -2.5f;
    public static final float WALK_SPEED = 0.4f;
    public static final float SPRINT_SPEED = 1.0f;

    public static PlayerState resolve(PlayerSnapshot s) {
        if (s.ridingBoat) return PlayerState.RIDING_BOAT;
        if (s.swimming || (s.inWater && !s.onGround)) return PlayerState.SWIMMING;
        if (s.crouching) return PlayerState.CROUCHING;
        if (!s.onGround) return s.vy < FALL_SPEED ? PlayerState.FALLING : PlayerState.JUMPING;
        float hs = (float) Math.sqrt(s.vx * s.vx + s.vz * s.vz);
        if (s.sprinting && hs > SPRINT_SPEED) return PlayerState.SPRINTING;
        if (hs > WALK_SPEED) return PlayerState.WALKING;
        return PlayerState.IDLE;
    }
}
