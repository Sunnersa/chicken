package io.github.adaptiveparticles.core;

/** Open boat hull (floor + four walls) made of plank-textured points. */
public final class BoatFormation implements FormationGenerator {
    private static final int GRID = 16;
    private static final float WIDTH = 1.1f, LENGTH = 1.4f, HEIGHT = 0.5f, FLOOR_Y = 0.05f;

    @Override public String id() { return "boat"; }
    @Override public float looseness() { return 0.01f; }
    @Override public float trailFactor() { return 0.4f; }

    @Override
    public void generate(int count, FormationParams params, FormationPoints out) {
        out.resize(count);
        // floor, left wall, right wall, front wall, back wall
        double[] area = {WIDTH * LENGTH, LENGTH * HEIGHT, LENGTH * HEIGHT, WIDTH * HEIGHT, WIDTH * HEIGHT};
        int[] alloc = new int[5];
        FormationUtil.allocate(area, count, alloc);
        float hw = WIDTH / 2f, hl = LENGTH / 2f;
        int idx = 0;
        for (int face = 0; face < 5; face++) {
            for (int k = 0; k < alloc[face]; k++) {
                int cx = Math.min(GRID - 1, (int) (FormationUtil.r2u(k, face * 29) * GRID));
                int cy = Math.min(GRID - 1, (int) (FormationUtil.r2v(k, face * 29) * GRID));
                float a = (cx + 0.5f) / GRID, b = (cy + 0.5f) / GRID;
                float x, y, z;
                switch (face) {
                    case 0:  x = (a - 0.5f) * WIDTH;  y = FLOOR_Y;                  z = (b - 0.5f) * LENGTH; break;
                    case 1:  x = hw;                  y = FLOOR_Y + HEIGHT * (1 - b); z = (a - 0.5f) * LENGTH; break;
                    case 2:  x = -hw;                 y = FLOOR_Y + HEIGHT * (1 - b); z = (a - 0.5f) * LENGTH; break;
                    case 3:  x = (a - 0.5f) * WIDTH;  y = FLOOR_Y + HEIGHT * (1 - b); z = hl;                  break;
                    default: x = (a - 0.5f) * WIDTH;  y = FLOOR_Y + HEIGHT * (1 - b); z = -hl;                 break;
                }
                out.set(idx++, x, y, z, BodyPart.NONE, TextureSlot.BOAT, a, b);
            }
        }
    }
}
