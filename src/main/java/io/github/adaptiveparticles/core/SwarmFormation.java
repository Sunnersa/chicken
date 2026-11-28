package io.github.adaptiveparticles.core;

/** Loose ellipsoid cloud hugging the body ("swarm form"), coloured with the player's skin palette. */
public final class SwarmFormation implements FormationGenerator {
    @Override public String id() { return "swarm"; }
    @Override public float looseness() { return 0.10f; }
    @Override public float trailFactor() { return 1.0f; }

    @Override
    public void generate(int count, FormationParams params, FormationPoints out) {
        out.resize(count);
        HumanModel model = HumanModel.of(params.slimArms);
        float[] uv = new float[4];
        for (int k = 0; k < count; k++) {
            float r = (float) Math.cbrt(Hash.unit(k, 101));
            float cz = 1f - 2f * Hash.unit(k, 102);
            float phi = (float) (2 * Math.PI) * Hash.unit(k, 103);
            float ring = (float) Math.sqrt(Math.max(0f, 1f - cz * cz));
            model.randomTexel(k * 6007 + 5, uv);
            out.set(k, 0.6f * r * ring * (float) Math.cos(phi), 0.95f + 0.95f * r * cz, 0.6f * r * ring * (float) Math.sin(phi),
                    BodyPart.NONE, TextureSlot.SKIN, uv[0], uv[1]);
            out.ou[k] = uv[2];
            out.ov[k] = uv[3];
        }
    }
}
