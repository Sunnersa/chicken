package io.github.adaptiveparticles.core;

/** Immutable-by-convention CPU texture in 0xAARRGGBB format, sampled with nearest-neighbour. */
public final class ArgbTexture {
    public final int width;
    public final int height;
    private final int[] pixels;

    public ArgbTexture(int width, int height, int[] argbPixels) {
        if (width <= 0 || height <= 0 || argbPixels == null || argbPixels.length != width * height) {
            throw new IllegalArgumentException("pixel array does not match " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.pixels = argbPixels;
    }

    public static ArgbTexture solid(int argb) {
        return new ArgbTexture(1, 1, new int[] {argb});
    }

    /** Samples at normalised coordinates (u,v) in [0,1]. */
    public int sample(float u, float v) {
        int x = (int) (u * width);
        int y = (int) (v * height);
        if (x < 0) x = 0; else if (x >= width) x = width - 1;
        if (y < 0) y = 0; else if (y >= height) y = height - 1;
        return pixels[y * width + x];
    }
}
