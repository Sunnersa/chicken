package io.github.adaptiveparticles.core;

/** Tiny allocation-free integer hash used for deterministic per-particle randomness. */
final class Hash {
    private Hash() {}

    static int mix(int x) {
        x ^= x >>> 16;
        x *= 0x7feb352d;
        x ^= x >>> 15;
        x *= 0x846ca68b;
        x ^= x >>> 16;
        return x;
    }

    /** Uniform float in [0,1). */
    static float unit(int x) {
        return (mix(x) >>> 8) * (1.0f / (1 << 24));
    }

    static float unit(int a, int b) {
        return unit(a * 0x9E3779B1 + b * 0x85EBCA6B + 0x27D4EB2F);
    }
}
