package io.github.adaptiveparticles.core;

/**
 * Smoothed body pose derived from the player state. Angles are radians. Rotation about the X axis uses
 * the matrix y' = y cos - z sin, z' = y sin + z cos, so a positive angle swings the lower end of a limb
 * backwards, leans the body forwards and nods the head down; a negative limb angle raises it forwards.
 */
final class Pose {
    private static final float TWO_PI = (float) (2 * Math.PI);

    float legR, legL, armR, armL;
    /** Outward arm roll (both arms), radians. */
    float armSpread;
    /** Head yaw relative to the body (positive = towards the player's right) and head pitch (positive = down). */
    float headYaw, headPitch;
    /** Forward lean of the whole body about the hips. */
    float bodyPitch;
    /** Blocks the body is lowered (crouching, sitting, swimming). */
    float bodyDrop;
    /** Uniform scale about the body centre (breathing). */
    float scale = 1f;
    /**
     * 0..1: how much the legs stay planted and shorten (knee bend) instead of following the body's lean and
     * drop. 1 while crouching so the feet remain on the ground.
     */
    float squat;

    private float walkPhase;

    void update(PlayerState st, PlayerSnapshot s, float hSpeed, ParticleConfig cfg, float dt, double time) {
        int fx = cfg.effects;
        boolean limb = Effect.has(fx, Effect.LIMB_ANIMATION);
        boolean posed = Effect.has(fx, Effect.STATE_POSES);
        boolean breath = Effect.has(fx, Effect.IDLE_BREATHING);
        boolean head = Effect.has(fx, Effect.HEAD_TRACKING);
        float as = cfg.animationSpeed;

        walkPhase += hSpeed * dt * 1.4f * as;
        if (walkPhase > TWO_PI) walkPhase -= TWO_PI * (int) (walkPhase / TWO_PI);
        float swing = (float) Math.sin(walkPhase);
        float t = (float) (time % 3600.0);

        float tLegR = 0, tLegL = 0, tArmR = 0, tArmL = 0, tSpread = 0, tPitch = 0, tDrop = 0, tScale = 1f, tSquat = 0;

        switch (st) {
            case WALKING: {
                float amp = Math.min(1.3f, hSpeed / 4.3f) * 0.85f;
                if (limb) { tLegR = amp * swing; tLegL = -tLegR; tArmR = -0.9f * tLegR; tArmL = -tArmR; }
                break;
            }
            case SPRINTING: {
                float amp = Math.min(1.5f, hSpeed / 5.6f) * 1.05f;
                if (limb) { tLegR = amp * swing; tLegL = -tLegR; tArmR = -0.95f * tLegR; tArmL = -tArmR; }
                if (posed) tPitch = 0.28f;
                break;
            }
            case JUMPING:
                if (posed) { tArmR = -0.9f; tArmL = -0.9f; tSpread = 0.35f; tLegR = -0.3f; tLegL = 0.4f; }
                break;
            case FALLING:
                if (posed) { tArmR = -2.5f; tArmL = -2.5f; tSpread = 0.9f; tLegR = 0.25f; tLegL = -0.15f; }
                break;
            case CROUCHING: {
                float amp = Math.min(1f, hSpeed / 4.3f) * 0.4f;
                if (limb) { tLegR = amp * swing; tLegL = -tLegR; tArmR = -0.9f * tLegR; tArmL = -tArmR; }
                if (posed) { tPitch = 0.5f; tDrop = 0.2f; tSquat = 1f; tArmR += -0.4f; tArmL += -0.4f; }
                break;
            }
            case SWIMMING:
                if (posed) { tPitch = 1.35f; tDrop = 0.35f; tArmR = -2.9f; tArmL = -2.9f; }
                if (limb) {
                    tLegR = 0.35f * (float) Math.sin(t * 9f * as);
                    tLegL = -tLegR;
                    tArmR = -2.1f + 0.9f * (float) Math.sin(t * 4.5f * as);
                    tArmL = -2.1f + 0.9f * (float) Math.sin(t * 4.5f * as + Math.PI);
                }
                break;
            case RIDING_BOAT:
                if (posed) { tLegR = -1.45f; tLegL = -1.45f; tDrop = 0.3f; tArmR = -0.9f; tArmL = -0.9f; }
                if (limb) {
                    float row = 0.5f * (float) Math.sin(t * 3f * as);
                    tArmR += row;
                    tArmL += row;
                }
                break;
            default: // IDLE
                if (limb) { tArmR = 0.04f * (float) Math.sin(t * 1.3f * as); tArmL = -tArmR; }
                if (breath) tScale = 1f + 0.015f * (float) Math.sin(t * 1.9f * as);
                break;
        }

        float yawRel = 0, pitch = 0;
        if (head) {
            yawRel = wrapDeg(s.headYawDeg - s.bodyYawDeg);
            yawRel = Math.max(-70f, Math.min(70f, yawRel)) * (float) (Math.PI / 180.0);
            pitch = Math.max(-60f, Math.min(60f, s.headPitchDeg)) * (float) (Math.PI / 180.0);
        }

        float k = 1f - (float) Math.exp(-16f * as * dt);
        float kh = 1f - (float) Math.exp(-22f * dt);
        legR += (tLegR - legR) * k;
        legL += (tLegL - legL) * k;
        armR += (tArmR - armR) * k;
        armL += (tArmL - armL) * k;
        armSpread += (tSpread - armSpread) * k;
        bodyPitch += (tPitch - bodyPitch) * k;
        bodyDrop += (tDrop - bodyDrop) * k;
        scale += (tScale - scale) * k;
        squat += (tSquat - squat) * k;
        headYaw += (yawRel - headYaw) * kh;
        headPitch += (pitch - headPitch) * kh;
    }

    static float wrapDeg(float d) {
        d %= 360f;
        if (d >= 180f) d -= 360f;
        else if (d < -180f) d += 360f;
        return d;
    }
}
