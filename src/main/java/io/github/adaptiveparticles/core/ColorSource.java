package io.github.adaptiveparticles.core;

/**
 * Resolves the color of a formation point. Textures are supplied by the adapter (skin, block faces,
 * boat planks); everything else is pure math. Not thread-safe: use from the render thread only.
 */
public final class ColorSource {
    private final ArgbTexture[] slots = new ArgbTexture[TextureSlot.COUNT];
    private final int[] partTint = new int[BodyPart.COUNT];
    private int version;

    public ColorMode mode = ColorMode.TEXTURE;
    public int primary = 0xFFFFAA33;
    public int secondary = 0xFF33AAFF;

    /** Incremented whenever textures or tints change; the system re-colors targets on change. */
    public int version() {
        return version;
    }

    public void setTexture(int slot, ArgbTexture texture) {
        slots[slot] = texture;
        version++;
    }

    public ArgbTexture texture(int slot) {
        return slots[slot];
    }

    /**
     * Blends a body part toward a color, e.g. armor. The alpha channel of {@code argb} is the blend
     * strength (0 = none, 255 = fully replaced).
     */
    public void setPartTint(int part, int argb) {
        partTint[part] = argb;
        version++;
    }

    public void clearTints() {
        java.util.Arrays.fill(partTint, 0);
        version++;
    }

    /** Color (ARGB) for point {@code i} of {@code pts}. */
    public int colorFor(FormationPoints pts, int i) {
        int argb;
        switch (mode) {
            case SOLID:
                argb = primary;
                break;
            case GRADIENT:
                argb = gradient(pts, i);
                break;
            default: {
                int slot = pts.slot[i];
                ArgbTexture tex = slot >= 0 ? slots[slot] : null;
                if (tex == null) {
                    argb = gradient(pts, i);
                } else {
                    argb = tex.sample(pts.u[i], pts.v[i]);
                    if (slot == TextureSlot.SKIN && pts.ou[i] >= 0f) {
                        int o = tex.sample(pts.ou[i], pts.ov[i]);
                        if ((o >>> 24) >= 128) argb = o;
                    }
                }
                break;
            }
        }
        int part = pts.part[i];
        if (part >= 0) {
            int t = partTint[part];
            int strength = t >>> 24;
            if (strength > 0) argb = lerp(argb, t | 0xFF000000, strength / 255f);
        }
        return argb | 0xFF000000;
    }

    private int gradient(FormationPoints pts, int i) {
        float range = pts.maxY - pts.minY;
        float h = range > 1e-4f ? (pts.y[i] - pts.minY) / range : 0f;
        return lerp(primary, secondary, h);
    }

    static int lerp(int a, int b, float t) {
        if (t <= 0f) return a;
        if (t >= 1f) return b;
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t + 0.5f);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t + 0.5f);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t + 0.5f);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
