package io.github.adaptiveparticles.core;

/** Fibonacci-lattice sphere around the body centre, slowly spinning, coloured with the player's skin palette. */
public final class SphereFormation implements FormationGenerator {
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));
    /** Height of the sphere centre above the feet. */
    public static final float CENTER_Y = 0.9f;

    @Override public String id() { return "sphere"; }
    @Override public float spinRate() { return 0.6f; }
    @Override public float looseness() { return 0.015f; }
    @Override public float trailFactor() { return 0.5f; }

    @Override
    public void generate(int count, FormationParams params, FormationPoints out) {
        out.resize(count);
        HumanModel model = HumanModel.of(params.slimArms);
        float[] uv = new float[4];
        float r = params.sphereRadius;
        for (int k = 0; k < count; k++) {
            double yy = 1.0 - 2.0 * (k + 0.5) / count;
            double ring = Math.sqrt(Math.max(0.0, 1.0 - yy * yy));
            double th = k * GOLDEN_ANGLE;
            model.randomTexel(k * 7919 + 13, uv);
            out.set(k, (float) (Math.cos(th) * ring * r), CENTER_Y + (float) (yy * r), (float) (Math.sin(th) * ring * r),
                    BodyPart.NONE, TextureSlot.SKIN, uv[0], uv[1]);
            out.ou[k] = uv[2];
            out.ov[k] = uv[3];
        }
    }
}
