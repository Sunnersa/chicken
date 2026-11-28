package io.github.adaptiveparticles.core;

/** Logical texture slots a formation point can take its color from. */
public final class TextureSlot {
    private TextureSlot() {}

    public static final int NONE = -1;
    /** 64x64 player skin (classic/slim layout, with second layer). */
    public static final int SKIN = 0;
    public static final int CUBE_TOP = 1;
    public static final int CUBE_BOTTOM = 2;
    public static final int CUBE_SIDE = 3;
    public static final int BOAT = 4;
    public static final int COUNT = 5;
}
