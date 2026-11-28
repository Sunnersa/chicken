package io.github.adaptiveparticles.core;

/**
 * Mutable, reusable description of the player for one frame. The adapter fills it in from the game
 * (interpolated with the partial tick) and passes it to {@link AdaptiveParticleSystem#update}.
 *
 * <p>Conventions: yaw in degrees using Minecraft's convention (0 = +Z/south, 90 = -X/west); pitch in
 * degrees, positive = looking down; velocities in blocks per second.
 */
public final class PlayerSnapshot {
    /** Interpolated position of the player's feet (world space). */
    public double x, y, z;
    public float bodyYawDeg, headYawDeg, headPitchDeg;
    /** Velocity in blocks per second. */
    public float vx, vy, vz;
    public boolean onGround = true;
    public boolean inWater;
    public boolean swimming;
    public boolean crouching;
    public boolean sprinting;
    public boolean ridingBoat;
    public boolean invisible;
    public boolean slimArms;
}
