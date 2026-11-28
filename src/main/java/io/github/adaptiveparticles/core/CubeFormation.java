package io.github.adaptiveparticles.core;

/**
 * Hollow cube standing on the ground, sized by {@link FormationParams#cubeSize}. Each face is a 16x16
 * texel grid, so with block textures supplied it reads as a voxel version of that block
 * (the "disguise" look). Use a size of about 2 to surround the player.
 */
public final class CubeFormation implements FormationGenerator {
    private static final int GRID = 16;

    @Override public String id() { return "cube"; }
    @Override public float looseness() { return 0.006f; }
    @Override public float trailFactor() { return 0.25f; }

    @Override
    public void generate(int count, FormationParams params, FormationPoints out) {
        out.resize(count);
        float s = params.cubeSize, half = s / 2f;
        int[] alloc = new int[6];
        FormationUtil.allocate(new double[] {1, 1, 1, 1, 1, 1}, count, alloc);
        int idx = 0;
        for (int face = 0; face < 6; face++) {
            for (int k = 0; k < alloc[face]; k++) {
                int cx = Math.min(GRID - 1, (int) (FormationUtil.r2u(k, face * 41) * GRID));
                int cy = Math.min(GRID - 1, (int) (FormationUtil.r2v(k, face * 41) * GRID));
                float a = (cx + 0.5f) / GRID, b = (cy + 0.5f) / GRID;
                float x, y, z;
                int slot;
                switch (face) {
                    case 0: x = (a - 0.5f) * s; y = s;            z = (b - 0.5f) * s; slot = TextureSlot.CUBE_TOP; break;
                    case 1: x = (a - 0.5f) * s; y = 0;            z = (0.5f - b) * s; slot = TextureSlot.CUBE_BOTTOM; break;
                    case 2: x = -half;          y = s * (1 - b);  z = (a - 0.5f) * s; slot = TextureSlot.CUBE_SIDE; break;
                    case 3: x = (a - 0.5f) * s; y = s * (1 - b);  z = half;            slot = TextureSlot.CUBE_SIDE; break;
                    case 4: x = half;           y = s * (1 - b);  z = (0.5f - a) * s;  slot = TextureSlot.CUBE_SIDE; break;
                    default: x = (0.5f - a) * s; y = s * (1 - b); z = -half;           slot = TextureSlot.CUBE_SIDE; break;
                }
                out.set(idx++, x, y, z, BodyPart.NONE, slot, a, b);
            }
        }
    }
}
