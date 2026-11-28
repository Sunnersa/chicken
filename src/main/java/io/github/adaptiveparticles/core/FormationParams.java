package io.github.adaptiveparticles.core;

/** Parameters that influence formation geometry. Part of the formation cache key. */
public final class FormationParams {
    public float cubeSize = 1.0f;
    public float sphereRadius = 1.1f;
    public boolean slimArms;

    public String key() {
        return Float.floatToIntBits(cubeSize) + ":" + Float.floatToIntBits(sphereRadius) + ":" + slimArms;
    }
}
