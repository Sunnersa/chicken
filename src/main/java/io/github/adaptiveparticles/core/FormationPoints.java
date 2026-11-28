package io.github.adaptiveparticles.core;

import java.util.Arrays;

/**
 * Rest-pose sample points of one formation, in the player-local frame: x = player's left, y = up
 * (0 at the feet), z = forward, units are blocks. Each point also says which texture slot / UV it
 * takes its color from and which body part it belongs to (for articulation).
 *
 * <p>After {@link #finish()} the points are sorted by height band then by angle around the Y axis.
 * Particle {@code i} always follows point {@code i}, so a morph moves feet to feet and head to head
 * and paths cross as little as possible.
 */
public final class FormationPoints {
    public int count;
    public float[] x = new float[0], y = new float[0], z = new float[0];
    /** Base-layer UV (fraction of the texture). */
    public float[] u = new float[0], v = new float[0];
    /** Overlay-layer UV, or negative when the point has no overlay. */
    public float[] ou = new float[0], ov = new float[0];
    public byte[] part = new byte[0], slot = new byte[0];
    public float minY, maxY;

    /** Sets the point count, (re)allocating arrays when needed, and clears the metadata. */
    public void resize(int n) {
        if (x.length < n) {
            x = new float[n]; y = new float[n]; z = new float[n];
            u = new float[n]; v = new float[n]; ou = new float[n]; ov = new float[n];
            part = new byte[n]; slot = new byte[n];
        }
        count = n;
        Arrays.fill(ou, 0, n, -1f);
        Arrays.fill(ov, 0, n, -1f);
        Arrays.fill(part, 0, n, (byte) BodyPart.NONE);
        Arrays.fill(slot, 0, n, (byte) TextureSlot.NONE);
    }

    public void set(int i, float px, float py, float pz, int bodyPart, int textureSlot, float tu, float tv) {
        x[i] = px; y[i] = py; z[i] = pz;
        part[i] = (byte) bodyPart;
        slot[i] = (byte) textureSlot;
        u[i] = tu; v[i] = tv;
    }

    /** Computes bounds and sorts the points. Called once by {@link FormationCache}. */
    void finish() {
        int n = count;
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (y[i] < lo) lo = y[i];
            if (y[i] > hi) hi = y[i];
        }
        if (n == 0) { lo = 0; hi = 0; }
        minY = lo;
        maxY = hi;

        float range = Math.max(hi - lo, 1e-4f);
        long[] keys = new long[n];
        for (int i = 0; i < n; i++) {
            int band = Math.min(255, (int) ((y[i] - lo) / range * 32f));
            double ang = Math.atan2(x[i], z[i]);
            int q = (int) ((ang + Math.PI) / (2 * Math.PI) * 65535.0);
            keys[i] = ((long) band << 48) | ((long) (q & 0xFFFF) << 24) | i;
        }
        Arrays.sort(keys);
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = (int) (keys[i] & 0xFFFFFF);

        x = permute(x, order); y = permute(y, order); z = permute(z, order);
        u = permute(u, order); v = permute(v, order); ou = permute(ou, order); ov = permute(ov, order);
        part = permute(part, order); slot = permute(slot, order);
    }

    private static float[] permute(float[] a, int[] order) {
        float[] r = new float[order.length];
        for (int i = 0; i < order.length; i++) r[i] = a[order[i]];
        return r;
    }

    private static byte[] permute(byte[] a, int[] order) {
        byte[] r = new byte[order.length];
        for (int i = 0; i < order.length; i++) r[i] = a[order[i]];
        return r;
    }
}
