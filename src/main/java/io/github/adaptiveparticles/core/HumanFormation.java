package io.github.adaptiveparticles.core;

/**
 * Voxelised player silhouette. Points sit on the centres of the skin's surface texels (so every particle
 * shows one exact skin pixel) and are distributed over the six body parts in proportion to surface area.
 */
public final class HumanFormation implements FormationGenerator {
    @Override public String id() { return "human"; }
    @Override public boolean articulated() { return true; }
    @Override public float looseness() { return 0.008f; }
    @Override public float trailFactor() { return 0.3f; }

    @Override
    public void generate(int count, FormationParams params, FormationPoints out) {
        HumanModel m = HumanModel.of(params.slimArms);
        out.resize(count);

        double[] weights = new double[HumanModel.FACE_TOTAL];
        for (int fi = 0; fi < weights.length; fi++) weights[fi] = m.faceArea(fi / HumanModel.FACES, fi % HumanModel.FACES);
        int[] alloc = new int[weights.length];
        FormationUtil.allocate(weights, count, alloc);

        float[] p = new float[3];
        int idx = 0;
        for (int fi = 0; fi < alloc.length; fi++) {
            int part = fi / HumanModel.FACES, face = fi % HumanModel.FACES;
            int cw = m.regionW(part, face), ch = m.regionH(part, face);
            int ru = m.regionU(part, face, false), rv = m.regionV(part, face, false);
            int ro = m.regionU(part, face, true), rw = m.regionV(part, face, true);
            for (int k = 0; k < alloc[fi]; k++) {
                int cx = Math.min(cw - 1, (int) (FormationUtil.r2u(k, fi * 37) * cw));
                int cy = Math.min(ch - 1, (int) (FormationUtil.r2v(k, fi * 37) * ch));
                m.facePoint(part, face, (cx + 0.5f) / cw, (cy + 0.5f) / ch, p);
                out.set(idx, p[0], p[1], p[2], part, TextureSlot.SKIN,
                        (ru + cx + 0.5f) / HumanModel.TEX_SIZE, (rv + cy + 0.5f) / HumanModel.TEX_SIZE);
                out.ou[idx] = (ro + cx + 0.5f) / HumanModel.TEX_SIZE;
                out.ov[idx] = (rw + cy + 0.5f) / HumanModel.TEX_SIZE;
                idx++;
            }
        }
    }
}
