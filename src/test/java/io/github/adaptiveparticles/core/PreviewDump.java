package io.github.adaptiveparticles.core;

import java.io.PrintWriter;

/** Dumps settled particle positions of several scenarios to CSV so they can be rendered offline. */
public final class PreviewDump {
    static ArgbTexture skin() {
        int[] px = new int[64 * 64];
        int skin = 0xFFC6926E, hair = 0xFF4A2C14, shirt = 0xFF2BB3C0, pants = 0xFF3A3FA0, shoe = 0xFF555555;
        java.util.Arrays.fill(px, skin);
        rect(px, 0, 0, 32, 16, hair);            // head: top/bottom/sides in hair
        rect(px, 8, 8, 8, 8, skin);              // face
        rect(px, 8, 8, 8, 3, hair);              // fringe
        rect(px, 9, 12, 2, 1, 0xFFFFFFFF); rect(px, 13, 12, 2, 1, 0xFFFFFFFF);
        rect(px, 10, 12, 1, 1, 0xFF3355CC); rect(px, 13, 12, 1, 1, 0xFF3355CC);
        rect(px, 11, 14, 2, 1, 0xFF8A4A3A);
        rect(px, 24, 8, 8, 8, hair);             // back of head
        rect(px, 16, 16, 24, 16, shirt);         // body
        rect(px, 40, 16, 16, 16, shirt);         // right arm
        rect(px, 44, 28, 4, 4, skin); rect(px, 48, 28, 4, 4, skin); rect(px, 40, 28, 4, 4, skin); rect(px, 52, 28, 4, 4, skin);
        rect(px, 32, 48, 16, 16, shirt);         // left arm
        rect(px, 36, 60, 4, 4, skin); rect(px, 40, 60, 4, 4, skin); rect(px, 32, 60, 4, 4, skin); rect(px, 44, 60, 4, 4, skin);
        rect(px, 0, 16, 16, 16, pants);          // right leg
        rect(px, 16, 48, 16, 16, pants);         // left leg
        rect(px, 4, 30, 4, 2, shoe); rect(px, 20, 62, 4, 2, shoe);
        // overlay layers transparent
        for (int y = 0; y < 16; y++) for (int x = 32; x < 64; x++) px[y * 64 + x] = 0;
        for (int y = 32; y < 48; y++) for (int x = 0; x < 64; x++) px[y * 64 + x] = 0;
        for (int y = 48; y < 64; y++) for (int x = 48; x < 64; x++) px[y * 64 + x] = 0;
        for (int y = 48; y < 64; y++) for (int x = 0; x < 16; x++) px[y * 64 + x] = 0;   // left pants overlay
        return new ArgbTexture(64, 64, px);
    }

    static void rect(int[] px, int x, int y, int w, int h, int c) {
        for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) px[j * 64 + i] = c;
    }

    static ArgbTexture grassTop() {
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) { float r = Hash.unit(i, 3); p[i] = r < 0.5f ? 0xFF5FA23A : r < 0.8f ? 0xFF4E8F2E : 0xFF6DB847; }
        return new ArgbTexture(16, 16, p);
    }

    static ArgbTexture grassSide() {
        int[] p = new int[256];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            float r = Hash.unit(x, y + 40);
            boolean green = y < 3 || (y < 5 && r < 0.5f);
            p[y * 16 + x] = green ? (r < 0.5f ? 0xFF5FA23A : 0xFF4E8F2E) : (r < 0.5f ? 0xFF866043 : 0xFF6B4A32);
        }
        return new ArgbTexture(16, 16, p);
    }

    static ArgbTexture dirt() {
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) p[i] = Hash.unit(i, 9) < 0.5f ? 0xFF866043 : 0xFF6B4A32;
        return new ArgbTexture(16, 16, p);
    }

    static ArgbTexture planks() {
        int[] p = new int[256];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p[y * 16 + x] = (y % 4 == 0) ? 0xFF8A6A3A : (Hash.unit(x, y) < 0.5f ? 0xFFB8945F : 0xFFA98550);
        return new ArgbTexture(16, 16, p);
    }

    static AdaptiveParticleSystem make(ParticleConfig c, int seed) {
        AdaptiveParticleSystem s = new AdaptiveParticleSystem(c, seed);
        s.colors().setTexture(TextureSlot.SKIN, skin());
        s.colors().setTexture(TextureSlot.CUBE_TOP, grassTop());
        s.colors().setTexture(TextureSlot.CUBE_SIDE, grassSide());
        s.colors().setTexture(TextureSlot.CUBE_BOTTOM, dirt());
        s.colors().setTexture(TextureSlot.BOAT, planks());
        return s;
    }

    static void emit(PrintWriter w, String name, AdaptiveParticleSystem s) {
        for (int i = 0; i < s.renderCount(); i++) {
            w.printf(java.util.Locale.ROOT, "%s,%.4f,%.4f,%.4f,%.4f,%d%n", name, s.renderX()[i], s.renderY()[i], s.renderZ()[i], s.renderSize()[i], s.renderArgb()[i]);
        }
    }

    public static void main(String[] a) throws Exception {
        try (PrintWriter w = new PrintWriter("/home/claude/preview.csv")) {
            ParticleConfig base = new ParticleConfig();
            base.baseParticles = 1500; base.particleSize = 0.05f;
            base.effects &= ~Effect.IDLE_BREATHING;   // crisp stills

            String[] names = {"idle", "walk", "sprint", "crouch", "swim_human", "sit_boat", "fall"};
            for (String n : names) {
                ParticleConfig c = new ParticleConfig(); c.baseParticles = 1500; c.particleSize = 0.05f; c.formation = "human";
                c.effects = base.effects;
                AdaptiveParticleSystem s = make(c, 1);
                PlayerSnapshot p = new PlayerSnapshot(); p.onGround = true;
                switch (n) {
                    case "walk": p.vx = 4.3f; break;
                    case "sprint": p.vx = 5.6f; p.sprinting = true; break;
                    case "crouch": p.crouching = true; break;
                    case "swim_human": p.swimming = true; p.inWater = true; p.onGround = false; break;
                    case "sit_boat": p.ridingBoat = true; break;
                    case "fall": p.onGround = false; p.vy = -9f; break;
                    default: break;
                }
                for (int i = 0; i < 300; i++) s.update(1f / 60f, p);
                emit(w, n, s);
            }
            for (String n : new String[] {"cube", "sphere", "boat", "swarm"}) {
                ParticleConfig c = new ParticleConfig(); c.baseParticles = 1500; c.particleSize = 0.05f; c.formation = n;
                c.effects = base.effects;
                AdaptiveParticleSystem s = make(c, 2);
                PlayerSnapshot p = new PlayerSnapshot(); p.onGround = true;
                for (int i = 0; i < 300; i++) s.update(1f / 60f, p);
                emit(w, n, s);
            }
            // morph strip human -> cube
            ParticleConfig c = new ParticleConfig(); c.baseParticles = 1500; c.particleSize = 0.05f; c.formation = "human"; c.effects = base.effects;
            AdaptiveParticleSystem s = make(c, 3);
            PlayerSnapshot p = new PlayerSnapshot(); p.onGround = true;
            for (int i = 0; i < 240; i++) s.update(1f / 60f, p);
            c.formation = "cube";
            float[] marks = {0.0f, 0.2f, 0.4f, 0.7f, 1.2f};
            float t = 0; int k = 0;
            for (int f = 0; f < 120 && k < marks.length; f++) {
                if (t >= marks[k] - 1e-4) { emit(w, "morph" + k, s); k++; }
                s.update(1f / 60f, p); t += 1f / 60f;
            }
        }
    }
}
