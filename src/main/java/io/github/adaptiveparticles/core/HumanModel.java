package io.github.adaptiveparticles.core;

/**
 * Geometry and skin-UV layout of the standard 64x64 player model (classic and slim arms).
 *
 * <p>Boxes are expressed in model pixels (y up, x = player's left, z = forward) and converted to blocks
 * with {@link #PX}. The UV layout is the standard Minecraft box unwrap: for a box of size (w,h,d) at
 * texture origin (u0,v0) the faces are top (u0+d, v0), bottom (u0+d+w, v0), right (u0, v0+d),
 * front (u0+d, v0+d), left (u0+d+w, v0+d), back (u0+2d+w, v0+d). The bottom face orientation is an
 * approximation (it is almost never visible).
 */
public final class HumanModel {
    /** Blocks per model pixel: the player model is drawn at 0.9375 scale, 16 px per block. */
    public static final float PX = 0.9375f / 16f;
    public static final int TEX_SIZE = 64;

    public static final int FACE_TOP = 0, FACE_BOTTOM = 1, FACE_RIGHT = 2, FACE_FRONT = 3, FACE_LEFT = 4, FACE_BACK = 5;
    public static final int FACES = 6;
    public static final int FACE_TOTAL = BodyPart.COUNT * FACES;

    private static final HumanModel CLASSIC = new HumanModel(false);
    private static final HumanModel SLIM = new HumanModel(true);

    public static HumanModel of(boolean slimArms) {
        return slimArms ? SLIM : CLASSIC;
    }

    private final int[] bx = new int[BodyPart.COUNT], by = new int[BodyPart.COUNT], bz = new int[BodyPart.COUNT];
    private final int[] bw = new int[BodyPart.COUNT], bh = new int[BodyPart.COUNT], bd = new int[BodyPart.COUNT];
    private final int[] u0 = new int[BodyPart.COUNT], v0 = new int[BodyPart.COUNT];
    private final int[] ou0 = new int[BodyPart.COUNT], ov0 = new int[BodyPart.COUNT];
    /** Articulation pivots in blocks. */
    public final float[] pivotX = new float[BodyPart.COUNT];
    public final float[] pivotY = new float[BodyPart.COUNT];

    private final int[] cumulativeArea = new int[FACE_TOTAL];
    private final int totalArea;

    private HumanModel(boolean slim) {
        int aw = slim ? 3 : 4;
        box(BodyPart.HEAD, -4, 24, -4, 8, 8, 8, 0, 0, 32, 0);
        box(BodyPart.BODY, -4, 12, -2, 8, 12, 4, 16, 16, 16, 32);
        box(BodyPart.RIGHT_ARM, -4 - aw, 12, -2, aw, 12, 4, 40, 16, 40, 32);
        box(BodyPart.LEFT_ARM, 4, 12, -2, aw, 12, 4, 32, 48, 48, 48);
        box(BodyPart.RIGHT_LEG, -4, 0, -2, 4, 12, 4, 0, 16, 0, 32);
        box(BodyPart.LEFT_LEG, 0, 0, -2, 4, 12, 4, 16, 48, 0, 48);

        setPivot(BodyPart.HEAD, 0, 24);
        setPivot(BodyPart.BODY, 0, 12);
        setPivot(BodyPart.RIGHT_ARM, -(4 + aw / 2f), 22);
        setPivot(BodyPart.LEFT_ARM, 4 + aw / 2f, 22);
        setPivot(BodyPart.RIGHT_LEG, -2, 12);
        setPivot(BodyPart.LEFT_LEG, 2, 12);

        int acc = 0;
        for (int fi = 0; fi < FACE_TOTAL; fi++) {
            acc += regionW(fi / FACES, fi % FACES) * regionH(fi / FACES, fi % FACES);
            cumulativeArea[fi] = acc;
        }
        totalArea = acc;
    }

    private void box(int p, int x, int y, int z, int w, int h, int d, int u, int v, int ou, int ov) {
        bx[p] = x; by[p] = y; bz[p] = z; bw[p] = w; bh[p] = h; bd[p] = d;
        u0[p] = u; v0[p] = v; ou0[p] = ou; ov0[p] = ov;
    }

    private void setPivot(int p, float xPx, float yPx) {
        pivotX[p] = xPx * PX;
        pivotY[p] = yPx * PX;
    }

    /** Width in texels of a face's texture region. */
    public int regionW(int part, int face) {
        switch (face) {
            case FACE_TOP: case FACE_BOTTOM: case FACE_FRONT: case FACE_BACK: return bw[part];
            default: return bd[part];
        }
    }

    public int regionH(int part, int face) {
        switch (face) {
            case FACE_TOP: case FACE_BOTTOM: return bd[part];
            default: return bh[part];
        }
    }

    /** Left edge (texels) of a face region in the base layer, or the overlay layer if {@code overlay}. */
    public int regionU(int part, int face, boolean overlay) {
        int o = overlay ? ou0[part] : u0[part];
        int d = bd[part], w = bw[part];
        switch (face) {
            case FACE_TOP: case FACE_FRONT: return o + d;
            case FACE_BOTTOM: case FACE_LEFT: return o + d + w;
            case FACE_RIGHT: return o;
            default: return o + 2 * d + w;
        }
    }

    public int regionV(int part, int face, boolean overlay) {
        int o = overlay ? ov0[part] : v0[part];
        return (face == FACE_TOP || face == FACE_BOTTOM) ? o : o + bd[part];
    }

    /** Number of surface texels of one face. */
    public int faceArea(int part, int face) {
        return regionW(part, face) * regionH(part, face);
    }

    /**
     * Position (in blocks) of the point at face-fraction (a,b) in [0,1]. {@code a} runs along the texture
     * u axis and {@code b} along the v axis, so texture orientation is respected.
     */
    public void facePoint(int part, int face, float a, float b, float[] out) {
        float x0 = bx[part], y0 = by[part], z0 = bz[part];
        float w = bw[part], h = bh[part], d = bd[part];
        float x1 = x0 + w, y1 = y0 + h, z1 = z0 + d;
        float px, py, pz;
        switch (face) {
            case FACE_TOP:    px = x0 + a * w; py = y1;         pz = z0 + b * d; break;
            case FACE_BOTTOM: px = x0 + a * w; py = y0;         pz = z1 - b * d; break;
            case FACE_RIGHT:  px = x0;         py = y1 - b * h; pz = z0 + a * d; break;
            case FACE_FRONT:  px = x0 + a * w; py = y1 - b * h; pz = z1;         break;
            case FACE_LEFT:   px = x1;         py = y1 - b * h; pz = z1 - a * d; break;
            default:          px = x1 - a * w; py = y1 - b * h; pz = z0;         break;
        }
        out[0] = px * PX;
        out[1] = py * PX;
        out[2] = pz * PX;
    }

    /**
     * Picks a pseudo-random skin texel, weighted by surface area, for formations that only want the
     * player's color palette. Writes {@code {u, v, ou, ov}} into {@code uv} and returns the body part.
     */
    public int randomTexel(int seed, float[] uv) {
        int r = (int) (Hash.unit(seed) * totalArea);
        if (r >= totalArea) r = totalArea - 1;
        int fi = 0;
        while (cumulativeArea[fi] <= r) fi++;
        int part = fi / FACES, face = fi % FACES;
        int cw = regionW(part, face), ch = regionH(part, face);
        int cx = Math.min(cw - 1, (int) (Hash.unit(seed, 1) * cw));
        int cy = Math.min(ch - 1, (int) (Hash.unit(seed, 2) * ch));
        uv[0] = (regionU(part, face, false) + cx + 0.5f) / TEX_SIZE;
        uv[1] = (regionV(part, face, false) + cy + 0.5f) / TEX_SIZE;
        uv[2] = (regionU(part, face, true) + cx + 0.5f) / TEX_SIZE;
        uv[3] = (regionV(part, face, true) + cy + 0.5f) / TEX_SIZE;
        return part;
    }
}
