package io.github.adaptiveparticles.core;

/** How particle colors are chosen. */
public enum ColorMode {
    /** Sample skin / block / boat textures (falls back to the gradient when a texture is missing). */
    TEXTURE,
    /** Every particle uses the primary color. */
    SOLID,
    /** Vertical gradient from primary (bottom) to secondary (top). */
    GRADIENT
}
