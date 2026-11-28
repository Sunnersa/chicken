package io.github.adaptiveparticles.core;

import java.io.StringReader;
import java.io.StringWriter;
import java.lang.management.ManagementFactory;
import java.util.Arrays;

/** Dependency-free test runner (no JUnit needed). Exit code 1 if any check fails. */
public final class CoreSelfTest {
    private static int passed, failed;

    private static void check(boolean ok, String name) {
        if (ok) { passed++; System.out.println("  PASS  " + name); }
        else { failed++; System.out.println("  FAIL  " + name); }
    }

    private static void section(String s) { System.out.println("\n[" + s + "]"); }

    private static boolean near(double a, double b, double eps) { return Math.abs(a - b) <= eps; }

    private static ParticleConfig quietConfig() {
        ParticleConfig c = new ParticleConfig();
        c.effects = 0;
        return c;
    }

    private static PlayerSnapshot snap() {
        PlayerSnapshot s = new PlayerSnapshot();
        s.onGround = true;
        return s;
    }

    private static void run(AdaptiveParticleSystem sys, PlayerSnapshot s, float seconds) {
        int frames = Math.round(seconds * 60f);
        for (int i = 0; i < frames; i++) sys.update(1f / 60f, s);
    }

    static final class FixedPoint implements FormationGenerator {
        final String id; final float x, y, z;
        FixedPoint(String id, float x, float y, float z) { this.id = id; this.x = x; this.y = y; this.z = z; }
        @Override public String id() { return id; }
        @Override public void generate(int count, FormationParams p, FormationPoints out) {
            out.resize(count);
            for (int i = 0; i < count; i++) out.set(i, x, y, z, BodyPart.NONE, TextureSlot.NONE, 0, 0);
        }
    }

    public static void main(String[] args) throws Exception {
        formations();
        stateResolver();
        coordinateFrame();
        followingAndConvergence();
        morphing();
        adaptation();
        densityAndFading();
        persistenceAndNetwork();
        allocationAndPerformance();

        System.out.println("\n==== " + passed + " passed, " + failed + " failed ====");
        System.exit(failed == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------------------------------
    static void formations() {
        section("formations");
        FormationParams params = new FormationParams();

        for (int n : new int[] {24, 200, 900, 4096}) {
            FormationPoints p = FormationCache.get(FormationRegistry.get("human"), n, params);
            check(p.count == n, "human count == " + n);
        }
        FormationPoints h = FormationCache.get(FormationRegistry.get("human"), 900, params);
        check(near(h.maxY, 32 * HumanModel.PX, 0.01) && h.minY >= -1e-4, "human height " + h.maxY + " ~ " + 32 * HumanModel.PX);

        boolean[] seen = new boolean[BodyPart.COUNT];
        boolean uvOk = true;
        for (int i = 0; i < h.count; i++) {
            seen[h.part[i]] = true;
            if (h.u[i] < 0 || h.u[i] > 1 || h.v[i] < 0 || h.v[i] > 1 || h.ou[i] < 0 || h.ou[i] > 1 || h.ov[i] < 0 || h.ov[i] > 1) uvOk = false;
        }
        boolean all = true;
        for (boolean b : seen) all &= b;
        check(all, "human has points on all 6 body parts");
        check(uvOk, "human UVs inside [0,1]");

        // determinism
        FormationPoints a = new FormationPoints(), b = new FormationPoints();
        FormationRegistry.get("human").generate(500, params, a);
        FormationRegistry.get("human").generate(500, params, b);
        check(Arrays.equals(Arrays.copyOf(a.x, 500), Arrays.copyOf(b.x, 500))
                && Arrays.equals(Arrays.copyOf(a.u, 500), Arrays.copyOf(b.u, 500)), "human generation is deterministic");

        // skin UV mapping: head front must map to skin region (8..16, 8..16)
        boolean headFrontOk = true; int headFront = 0;
        double headZ = 4 * HumanModel.PX;
        for (int i = 0; i < h.count; i++) {
            if (h.part[i] == BodyPart.HEAD && near(h.z[i], headZ, 1e-4)) {
                headFront++;
                if (!(h.u[i] > 8f / 64 && h.u[i] < 16f / 64 && h.v[i] > 8f / 64 && h.v[i] < 16f / 64)) headFrontOk = false;
                if (!(h.ou[i] > 40f / 64 && h.ou[i] < 48f / 64 && h.ov[i] > 8f / 64 && h.ov[i] < 16f / 64)) headFrontOk = false;
            }
        }
        check(headFront > 5 && headFrontOk, "head front face -> skin (8..16,8..16), hat layer (40..48,8..16) [" + headFront + " pts]");

        // body front orientation: u must grow with +x (player's left)
        double sx = 0, su = 0, sxu = 0, sxx = 0, suu = 0; int m = 0;
        double bodyZ = 2 * HumanModel.PX; boolean bodyRegion = true;
        FormationPoints big = FormationCache.get(FormationRegistry.get("human"), 4096, params);
        for (int i = 0; i < big.count; i++) {
            if (big.part[i] == BodyPart.BODY && near(big.z[i], bodyZ, 1e-4)) {
                m++; sx += big.x[i]; su += big.u[i]; sxu += big.x[i] * big.u[i]; sxx += big.x[i] * big.x[i]; suu += big.u[i] * big.u[i];
                if (!(big.u[i] > 20f / 64 && big.u[i] < 28f / 64 && big.v[i] > 20f / 64 && big.v[i] < 32f / 64)) bodyRegion = false;
            }
        }
        double corr = (m * sxu - sx * su) / Math.sqrt((m * sxx - sx * sx) * (m * suu - su * su));
        check(bodyRegion && m > 20, "body front face -> skin (20..28,20..32)");
        check(corr > 0.95, "front-face u increases towards player's left (+x), corr=" + String.format("%.3f", corr));

        // limbs on the correct sides
        boolean sides = true;
        for (int i = 0; i < h.count; i++) {
            if (h.part[i] == BodyPart.RIGHT_ARM && h.x[i] > 0) sides = false;
            if (h.part[i] == BodyPart.LEFT_ARM && h.x[i] < 0) sides = false;
            if (h.part[i] == BodyPart.RIGHT_LEG && h.x[i] > 1e-4) sides = false;
            if (h.part[i] == BodyPart.LEFT_LEG && h.x[i] < -1e-4) sides = false;
        }
        check(sides, "right limbs at -x, left limbs at +x");

        // sort order: feet-first
        double lo = 0, hi = 0; int q = h.count / 10;
        for (int i = 0; i < q; i++) { lo += h.y[i]; hi += h.y[h.count - 1 - i]; }
        check(lo / q < 0.35 && hi / q > 1.4, "points sorted by height (low avg " + String.format("%.2f", lo / q) + ", high avg " + String.format("%.2f", hi / q) + ")");

        // slim arms
        FormationParams slim = new FormationParams(); slim.slimArms = true;
        FormationPoints hs = FormationCache.get(FormationRegistry.get("human"), 900, slim);
        double maxArmX = 0;
        for (int i = 0; i < hs.count; i++) if (hs.part[i] == BodyPart.LEFT_ARM) maxArmX = Math.max(maxArmX, hs.x[i]);
        check(near(maxArmX, 7 * HumanModel.PX, 1e-3), "slim left arm ends at 7px");

        // cube
        FormationParams cp = new FormationParams(); cp.cubeSize = 2f;
        FormationPoints cube = FormationCache.get(FormationRegistry.get("cube"), 600, cp);
        boolean onSurface = cube.count == 600;
        for (int i = 0; i < cube.count; i++) {
            boolean surf = near(Math.abs(cube.x[i]), 1, 1e-4) || near(Math.abs(cube.z[i]), 1, 1e-4) || near(cube.y[i], 0, 1e-4) || near(cube.y[i], 2, 1e-4);
            boolean inside = Math.abs(cube.x[i]) <= 1.0001 && Math.abs(cube.z[i]) <= 1.0001 && cube.y[i] >= -1e-4 && cube.y[i] <= 2.0001;
            onSurface &= surf && inside;
        }
        check(onSurface, "cube (size 2): 600 points all on the surface, ground to 2 blocks");

        // sphere
        FormationPoints sph = FormationCache.get(FormationRegistry.get("sphere"), 700, params);
        boolean onSphere = sph.count == 700;
        for (int i = 0; i < sph.count; i++) {
            double d = Math.sqrt(sph.x[i] * sph.x[i] + (sph.y[i] - 0.9) * (sph.y[i] - 0.9) + sph.z[i] * sph.z[i]);
            onSphere &= near(d, params.sphereRadius, 1e-3);
        }
        check(onSphere, "sphere: all points at radius " + params.sphereRadius);

        // boat + swarm
        FormationPoints boat = FormationCache.get(FormationRegistry.get("boat"), 500, params);
        boolean inBoat = boat.count == 500;
        for (int i = 0; i < boat.count; i++) inBoat &= Math.abs(boat.x[i]) <= 0.5501 && Math.abs(boat.z[i]) <= 0.7001 && boat.y[i] >= 0.0499 && boat.y[i] <= 0.5501;
        check(inBoat, "boat: 500 points inside hull bounds");
        FormationPoints sw = FormationCache.get(FormationRegistry.get("swarm"), 500, params);
        boolean inSwarm = sw.count == 500;
        for (int i = 0; i < sw.count; i++) {
            double e = Math.pow(sw.x[i] / 0.6, 2) + Math.pow((sw.y[i] - 0.95) / 0.95, 2) + Math.pow(sw.z[i] / 0.6, 2);
            inSwarm &= e <= 1.001;
        }
        check(inSwarm, "swarm: 500 points inside body ellipsoid");

        // registry
        FormationRegistry.register(new FixedPoint("custom-test", 0, 1, 0));
        check(FormationRegistry.get("custom-test") != null, "custom formation can be registered");
        boolean rejected = false;
        try { FormationRegistry.register(new FixedPoint("Bad Id!", 0, 0, 0)); } catch (IllegalArgumentException e) { rejected = true; }
        check(rejected, "invalid formation id rejected");
        check(FormationRegistry.getOrDefault("does-not-exist").id().equals("human"), "unknown id falls back to human");
    }

    // ------------------------------------------------------------------------------------------
    static void stateResolver() {
        section("state resolver");
        PlayerSnapshot s = snap();
        check(StateResolver.resolve(s) == PlayerState.IDLE, "idle");
        s.vx = 4.3f; check(StateResolver.resolve(s) == PlayerState.WALKING, "walking");
        s.sprinting = true; s.vx = 5.6f; check(StateResolver.resolve(s) == PlayerState.SPRINTING, "sprinting");
        s = snap(); s.onGround = false; s.vy = 6f; check(StateResolver.resolve(s) == PlayerState.JUMPING, "jumping");
        s.vy = -8f; check(StateResolver.resolve(s) == PlayerState.FALLING, "falling");
        s = snap(); s.crouching = true; check(StateResolver.resolve(s) == PlayerState.CROUCHING, "crouching");
        s = snap(); s.swimming = true; check(StateResolver.resolve(s) == PlayerState.SWIMMING, "swimming (pose)");
        s = snap(); s.inWater = true; s.onGround = false; check(StateResolver.resolve(s) == PlayerState.SWIMMING, "in water, off ground = swimming");
        s = snap(); s.inWater = true; check(StateResolver.resolve(s) == PlayerState.IDLE, "wading on the bottom is not swimming");
        s = snap(); s.ridingBoat = true; s.inWater = true; s.onGround = false; check(StateResolver.resolve(s) == PlayerState.RIDING_BOAT, "boat has priority");
    }

    // ------------------------------------------------------------------------------------------
    static void coordinateFrame() {
        section("coordinate frame (Minecraft yaw convention)");
        FormationRegistry.register(new FixedPoint("pt-forward", 0, 1, 1));
        FormationRegistry.register(new FixedPoint("pt-left", 1, 1, 0));
        ParticleConfig c = quietConfig();

        c.formation = "pt-forward";
        AdaptiveParticleSystem sys = new AdaptiveParticleSystem(c, 1);
        PlayerSnapshot s = snap();
        run(sys, s, 2f);
        check(near(sys.renderX()[0], 0, 1e-3) && near(sys.renderY()[0], 1, 1e-3) && near(sys.renderZ()[0], 1, 1e-3), "yaw 0: forward = +Z");
        s.bodyYawDeg = 90f; sys.update(1f / 60f, s);
        check(near(sys.renderX()[0], -1, 1e-3) && near(sys.renderZ()[0], 0, 1e-3), "yaw 90: forward = -X (west)");
        s.bodyYawDeg = 180f; sys.update(1f / 60f, s);
        check(near(sys.renderZ()[0], -1, 1e-3), "yaw 180: forward = -Z (north)");

        c.formation = "pt-left";
        AdaptiveParticleSystem sys2 = new AdaptiveParticleSystem(c, 2);
        s = snap();
        run(sys2, s, 2f);
        check(near(sys2.renderX()[0], 1, 1e-3) && near(sys2.renderZ()[0], 0, 1e-3), "yaw 0: player's left = +X (east)");
        s.bodyYawDeg = 90f; sys2.update(1f / 60f, s);
        check(near(sys2.renderZ()[0], 1, 1e-3) && near(sys2.renderX()[0], 0, 1e-3), "yaw 90: player's left = +Z (south)");
    }

    // ------------------------------------------------------------------------------------------
    static void followingAndConvergence() {
        section("following + convergence");
        ParticleConfig c = quietConfig();
        c.formation = "human";
        AdaptiveParticleSystem sys = new AdaptiveParticleSystem(c, 3);
        PlayerSnapshot s = snap();
        run(sys, s, 3f);
        check(sys.debugMaxError() < 1e-3, "all particles settle on their targets (max err " + sys.debugMaxError() + ")");
        check(sys.renderCount() == sys.activeCount() && sys.activeCount() == 900, "900 particles rendered by default");

        // moving + turning player, no limb animation: local state must not move at all (zero lag)
        float[] before = sys.debugLocal(100);
        for (int i = 0; i < 120; i++) {
            s.x += 0.08; s.z += 0.03; s.vx = 4.8f; s.vz = 1.8f; s.bodyYawDeg += 3f;
            sys.update(1f / 60f, s);
        }
        float[] after = sys.debugLocal(100);
        check(Arrays.equals(before, after), "player-local particle state is unaffected by player movement/rotation");

        // full effects: walking at speed, tracking error stays small
        ParticleConfig full = new ParticleConfig();
        full.formation = "human";
        AdaptiveParticleSystem sys2 = new AdaptiveParticleSystem(full, 4);
        PlayerSnapshot w = snap();
        run(sys2, w, 2f);
        double worst = 0;
        w.vx = 4.3f;
        for (int i = 0; i < 300; i++) {
            w.x += 4.3 / 60;
            sys2.update(1f / 60f, w);
            if (i > 60) worst = Math.max(worst, sys2.debugMaxError());
        }
        check(sys2.state() == PlayerState.WALKING, "walking detected");
        check(worst < 0.25, "walking with limb swing: worst tracking error " + String.format("%.3f", worst) + " blocks (< 0.25)");

        // frame-rate independence: 30 fps vs 144 fps reach the same settled state
        AdaptiveParticleSystem a = new AdaptiveParticleSystem(quietConfig(), 5), b = new AdaptiveParticleSystem(quietConfig(), 5);
        PlayerSnapshot sa = snap(), sb = snap();
        for (int i = 0; i < 90; i++) a.update(1f / 30f, sa);
        for (int i = 0; i < 432; i++) b.update(1f / 144f, sb);
        check(a.debugMaxError() < 1e-3 && b.debugMaxError() < 1e-3, "settles at 30 fps and 144 fps");

        // huge frame spike must not explode
        AdaptiveParticleSystem sp = new AdaptiveParticleSystem(new ParticleConfig(), 6);
        PlayerSnapshot ss = snap();
        run(sp, ss, 1f);
        sp.update(5f, ss);
        boolean finite = true;
        for (int i = 0; i < sp.renderCount(); i++) finite &= Float.isFinite(sp.renderX()[i]) && Math.abs(sp.renderX()[i]) < 16;
        check(finite, "5 second frame spike is clamped, output finite");
    }

    // ------------------------------------------------------------------------------------------
    static void morphing() {
        section("morph transitions");
        ParticleConfig c = quietConfig();
        c.formation = "human";
        AdaptiveParticleSystem sys = new AdaptiveParticleSystem(c, 7);
        sys.colors().setTexture(TextureSlot.SKIN, ArgbTexture.solid(0xFFFF0000));
        sys.colors().setTexture(TextureSlot.CUBE_SIDE, ArgbTexture.solid(0xFF0000FF));
        sys.colors().setTexture(TextureSlot.CUBE_TOP, ArgbTexture.solid(0xFF0000FF));
        sys.colors().setTexture(TextureSlot.CUBE_BOTTOM, ArgbTexture.solid(0xFF0000FF));
        PlayerSnapshot s = snap();
        run(sys, s, 3f);
        check((sys.renderArgb()[0] & 0xFFFFFF) == 0xFF0000, "human particles take skin color");

        c.formation = "cube";
        run(sys, s, 0.35f);
        double mid = sys.debugMaxError();
        boolean bounded = true;
        for (int i = 0; i < sys.renderCount(); i++) bounded &= Float.isFinite(sys.renderY()[i]) && Math.abs(sys.renderY()[i]) < 6 && Math.abs(sys.renderX()[i]) < 6;
        check(mid > 0.2, "mid-morph particles are still travelling (err " + String.format("%.2f", mid) + ")");
        check(bounded, "mid-morph positions stay bounded and finite");
        run(sys, s, 3f);
        check(sys.debugMaxError() < 1e-3, "morph completes: all particles on cube points");
        int rgb = sys.renderArgb()[0] & 0xFFFFFF;
        boolean blue = true;
        for (int i = 0; i < sys.renderCount(); i++) { int v = sys.renderArgb()[i] & 0xFFFFFF; blue &= (v >> 16) < 3 && (v & 255) > 252; }
        check(blue, "colors blend from skin red to block blue (sample 0x" + Integer.toHexString(rgb) + ")");
        check(sys.activeFormationId().equals("cube"), "active formation id = cube");

        // morph chains: switch again before the first finished
        c.formation = "sphere"; run(sys, s, 0.2f);
        c.formation = "human"; run(sys, s, 4f);
        check(sys.debugMaxError() < 1e-3, "interrupted morph chain still converges");

        // solid and gradient color modes
        c.colorMode = ColorMode.SOLID; c.primaryColor = 0xFF00FF00;
        run(sys, s, 3f);
        check((sys.renderArgb()[10] & 0xFFFFFF) == 0x00FF00, "SOLID color mode");
        c.colorMode = ColorMode.GRADIENT; c.primaryColor = 0xFF000000; c.secondaryColor = 0xFFFFFFFF;
        run(sys, s, 3f);
        int lowC = sys.renderArgb()[0] & 255, highC = sys.renderArgb()[sys.renderCount() - 1] & 255;
        check(lowC < 40 && highC > 215, "GRADIENT color mode (bottom " + lowC + ", top " + highC + ")");

        // armor tint on the helmet only
        AdaptiveParticleSystem t = new AdaptiveParticleSystem(quietConfig(), 8);
        t.colors().setTexture(TextureSlot.SKIN, ArgbTexture.solid(0xFF808080));
        t.colors().setPartTint(BodyPart.HEAD, 0xFFFFD700);
        run(t, snap(), 1f);
        FormationPoints hp = FormationCache.get(FormationRegistry.get("human"), 900, new FormationParams());
        boolean tintOk = true;
        for (int i = 0; i < hp.count; i++) {
            int rgbp = t.renderArgb()[i] & 0xFFFFFF;
            tintOk &= (hp.part[i] == BodyPart.HEAD) == (rgbp == 0xFFD700);
        }
        check(tintOk, "part tint (gold helmet) affects only head particles");
    }

    // ------------------------------------------------------------------------------------------
    static void adaptation() {
        section("adaptation to player state");
        ParticleConfig auto = new ParticleConfig();
        AdaptiveParticleSystem sys = new AdaptiveParticleSystem(auto, 9);
        PlayerSnapshot s = snap();
        run(sys, s, 1f);
        check(sys.activeFormationId().equals("human"), "auto: standing -> human");
        s.swimming = true; s.inWater = true; s.onGround = false;
        run(sys, s, 1f);
        check(sys.state() == PlayerState.SWIMMING && sys.activeFormationId().equals("boat"), "auto: swimming -> boat");
        s.swimming = false; s.inWater = false; s.onGround = true;
        run(sys, s, 4f);
        check(sys.activeFormationId().equals("human") && sys.debugMaxError() < 0.02, "auto: back to human and settled");

        // pose checks on a fixed human formation
        ParticleConfig fix = quietConfig();
        fix.formation = "human"; fix.effects = Effect.STATE_POSES | Effect.LIMB_ANIMATION;
        AdaptiveParticleSystem st = new AdaptiveParticleSystem(fix, 10);
        PlayerSnapshot p = snap();
        run(st, p, 2f);
        float standingTop = maxLocalY(st);

        p.crouching = true; run(st, p, 2f);
        float crouchTop = maxLocalY(st);
        check(crouchTop < standingTop - 0.15f, "crouch lowers the head (" + String.format("%.2f", standingTop) + " -> " + String.format("%.2f", crouchTop) + ")");
        check(minLocalY(st) > -0.03f, "crouch keeps the feet on the ground (lowest particle y=" + String.format("%.3f", minLocalY(st)) + ")");
        p.crouching = false;

        // regression: no standing/moving pose may sink the feet below the ground
        float worstFeet = 0;
        PlayerSnapshot q = snap();
        for (int pass = 0; pass < 5; pass++) {
            q = snap();
            switch (pass) {
                case 0: break;
                case 1: q.vx = 4.3f; break;
                case 2: q.vx = 5.6f; q.sprinting = true; break;
                case 3: q.onGround = false; q.vy = 5f; break;
                default: q.onGround = false; q.vy = -9f; break;
            }
            AdaptiveParticleSystem ps = new AdaptiveParticleSystem(fix, 20 + pass);
            for (int i = 0; i < 240; i++) { ps.update(1f / 60f, q); worstFeet = Math.min(worstFeet, minLocalY(ps)); }
        }
        check(worstFeet > -0.05f, "idle/walk/sprint/jump/fall never push feet below ground (worst " + String.format("%.3f", worstFeet) + ")");

        p.swimming = true; p.inWater = true; p.onGround = false; run(st, p, 2f);
        float swimTop = maxLocalY(st), zMin = Float.MAX_VALUE, zMax = -Float.MAX_VALUE;
        for (int i = 0; i < st.activeCount(); i++) { float z = st.debugLocal(i)[2]; zMin = Math.min(zMin, z); zMax = Math.max(zMax, z); }
        check(swimTop < 1.1f && (zMax - zMin) > 1.5f, "swimming body is horizontal (top " + String.format("%.2f", swimTop) + ", length " + String.format("%.2f", zMax - zMin) + ")");
        p.swimming = false; p.inWater = false; p.onGround = true;

        p.ridingBoat = true; run(st, p, 2f);
        check(near(st.debugPose().legR, -1.45f - 0f, 0.1f) , "riding a boat: legs forward in seated pose (" + String.format("%.2f", st.debugPose().legR) + " rad)");
        p.ridingBoat = false;

        p.onGround = false; p.vy = -9f; run(st, p, 2f);
        check(st.state() == PlayerState.FALLING && st.debugPose().armR < -2.4f, "falling: arms thrown up");
        float armTip = 0;
        for (int i = 0; i < st.activeCount(); i++) armTip = Math.max(armTip, Math.abs(st.debugLocal(i)[0]));
        check(armTip > 0.7f, "falling: arms form a V away from the body (max |x| " + String.format("%.2f", armTip) + " > 0.7)");
        p.onGround = true; p.vy = 0; run(st, p, 2f);

        // effect toggles
        fix.setEffect(Effect.STATE_POSES, false);
        p.swimming = true; p.inWater = true; p.onGround = false; run(st, p, 2f);
        check(near(st.debugPose().bodyPitch, 0f, 1e-3), "STATE_POSES disabled: no swim pitch");
        fix.setEffect(Effect.STATE_POSES, true);
        run(st, p, 2f);
        check(st.debugPose().bodyPitch > 1.2f, "STATE_POSES re-enabled: pitch " + String.format("%.2f", st.debugPose().bodyPitch));
        p.swimming = false; p.inWater = false; p.onGround = true; run(st, p, 1f);

        // limb animation toggle: walking swing only when enabled
        p.vx = 4.3f;
        fix.setEffect(Effect.LIMB_ANIMATION, false);
        float maxOff = 0;
        for (int i = 0; i < 120; i++) { st.update(1f / 60f, p); maxOff = Math.max(maxOff, Math.abs(st.debugPose().legR)); }
        fix.setEffect(Effect.LIMB_ANIMATION, true);
        float maxOn = 0;
        for (int i = 0; i < 120; i++) { st.update(1f / 60f, p); maxOn = Math.max(maxOn, Math.abs(st.debugPose().legR)); }
        check(maxOff < 1e-3 && maxOn > 0.4f, "LIMB_ANIMATION toggle (off " + maxOff + ", on " + String.format("%.2f", maxOn) + ")");

        // head tracking
        AdaptiveParticleSystem ht = new AdaptiveParticleSystem(fix, 11);
        fix.setEffect(Effect.HEAD_TRACKING, true);
        PlayerSnapshot hp = snap(); hp.headYawDeg = 45f; hp.headPitchDeg = 30f;
        run(ht, hp, 1f);
        check(near(ht.debugPose().headYaw, Math.toRadians(45), 0.02) && near(ht.debugPose().headPitch, Math.toRadians(30), 0.02), "head follows camera yaw/pitch");
    }

    private static float minLocalY(AdaptiveParticleSystem s) {
        float m = Float.MAX_VALUE;
        for (int i = 0; i < s.activeCount(); i++) m = Math.min(m, s.debugLocal(i)[1]);
        return m;
    }

    private static float maxLocalY(AdaptiveParticleSystem s) {
        float m = -Float.MAX_VALUE;
        for (int i = 0; i < s.activeCount(); i++) m = Math.max(m, s.debugLocal(i)[1]);
        return m;
    }

    // ------------------------------------------------------------------------------------------
    static void densityAndFading() {
        section("density, LOD, visibility");
        ParticleConfig c = quietConfig();
        c.formation = "human";
        AdaptiveParticleSystem sys = new AdaptiveParticleSystem(c, 12);
        PlayerSnapshot s = snap();
        run(sys, s, 1f);
        c.density = 0.5f; run(sys, s, 1f);
        check(sys.activeCount() == 450, "density 0.5 -> 450 particles");
        c.density = 2f; run(sys, s, 3f);
        check(sys.activeCount() == 1800 && sys.debugMaxError() < 1e-3, "density 2.0 -> 1800 particles, settled");
        c.density = 100f; c.sanitize(); sys.update(1f / 60f, s);
        check(sys.activeCount() == 3600, "density clamped to 4.0 by sanitize (3600)");
        c.density = 1f; sys.setDetail(0.25f); run(sys, s, 1f);
        check(sys.activeCount() == 225, "LOD 0.25 -> 225 particles");
        sys.setDetail(1f); c.particleSize = 0.1f; sys.update(1f / 60f, s);
        check(near(sys.renderSize()[0], 0.1f, 0.03f), "particle size follows config");

        s.invisible = true; run(sys, s, 2f);
        check(sys.renderCount() == 0, "invisible player: nothing drawn after fade");
        s.invisible = false; run(sys, s, 2f);
        check(sys.renderCount() > 0, "visible again");
        c.enabled = false; run(sys, s, 2f);
        check(sys.renderCount() == 0, "mod disabled: nothing drawn");
    }

    // ------------------------------------------------------------------------------------------
    static void persistenceAndNetwork() throws Exception {
        section("config persistence + network codec");
        ParticleConfig c = new ParticleConfig();
        c.density = 1.7f; c.speed = 2.2f; c.particleSize = 0.08f; c.animationSpeed = 1.3f; c.formation = "cube";
        c.colorMode = ColorMode.GRADIENT; c.primaryColor = 0xFF112233; c.secondaryColor = 0x80445566;
        c.setEffect(Effect.MOTION_TRAIL, false); c.stateFormation[PlayerState.FALLING.ordinal()] = "swarm";
        StringWriter w = new StringWriter(); c.save(w);
        ParticleConfig r = ParticleConfig.load(new StringReader(w.toString()));
        check(near(r.density, 1.7f, 1e-3) && near(r.speed, 2.2f, 1e-3) && near(r.particleSize, 0.08f, 1e-3) && near(r.animationSpeed, 1.3f, 1e-3), "numeric settings round-trip");
        check(r.formation.equals("cube") && r.colorMode == ColorMode.GRADIENT && r.primaryColor == 0xFF112233 && r.secondaryColor == 0x80445566, "formation/color settings round-trip");
        check(!Effect.has(r.effects, Effect.MOTION_TRAIL) && Effect.has(r.effects, Effect.LIMB_ANIMATION), "effect flags round-trip");
        check(r.stateFormation[PlayerState.FALLING.ordinal()].equals("swarm") && r.stateFormation[PlayerState.SWIMMING.ordinal()].equals("boat"), "per-state formations round-trip");

        ParticleConfig bad = ParticleConfig.load(new StringReader("density=abc\nspeed=999\nparticleSize=-4\ncolorMode=nonsense\nprimaryColor=zzz\nformation=  \nmaxParticles=99999999\n"));
        check(near(bad.density, 1f, 1e-6) && near(bad.speed, 3f, 1e-6) && near(bad.particleSize, 0.01f, 1e-6)
                && bad.colorMode == ColorMode.TEXTURE && bad.primaryColor == 0xFFFFAA33 && bad.formation.equals("auto") && bad.maxParticles == 16384,
                "invalid/out-of-range values are ignored or clamped");
        ParticleConfig nan = new ParticleConfig(); nan.density = Float.NaN; nan.sanitize();
        check(!Float.isNaN(nan.density), "NaN is sanitised");

        ParticleStyle st = ParticleStyle.from(c, "minecraft:oak_log");
        ParticleStyle d = ParticleStyle.decode(st.encode());
        check(d.formation.equals("cube") && d.colorMode == ColorMode.GRADIENT && d.primaryColor == 0xFF112233 && d.effects == c.effects && d.disguiseBlock.equals("minecraft:oak_log"), "style encode/decode round-trip (" + st.encode().length + " bytes)");
        byte[] good = st.encode();
        check(throwsDecode(new byte[0]), "decode rejects empty payload");
        byte[] badVer = good.clone(); badVer[0] = 9;
        check(throwsDecode(badVer), "decode rejects unknown version");
        check(throwsDecode(Arrays.copyOf(good, good.length - 3)), "decode rejects truncated payload");
        check(throwsDecode(Arrays.copyOf(good, good.length + 2)), "decode rejects trailing bytes");
        check(throwsDecode(new byte[300]), "decode rejects oversized payload");
        ParticleStyle evil = new ParticleStyle(); evil.formation = "UPPER case!";
        boolean encThrows = false; try { evil.encode(); } catch (IllegalArgumentException e) { encThrows = true; }
        check(encThrows, "encode rejects invalid id strings");
    }

    private static boolean throwsDecode(byte[] b) {
        try { ParticleStyle.decode(b); return false; } catch (IllegalArgumentException e) { return true; }
    }

    // ------------------------------------------------------------------------------------------
    static void allocationAndPerformance() {
        section("allocation + performance");
        ParticleConfig c = new ParticleConfig();
        c.formation = "human";
        AdaptiveParticleSystem sys = new AdaptiveParticleSystem(c, 13);
        PlayerSnapshot s = snap();
        s.vx = 4.3f;
        for (int i = 0; i < 1500; i++) { s.x += 0.07; s.bodyYawDeg += 0.5f; sys.update(1f / 60f, s); }

        com.sun.management.ThreadMXBean mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().threadId();
        long b0 = mx.getThreadAllocatedBytes(tid);
        int frames = 3000;
        for (int i = 0; i < frames; i++) { s.x += 0.07; s.bodyYawDeg += 0.5f; sys.update(1f / 60f, s); }
        long perFrame = (mx.getThreadAllocatedBytes(tid) - b0) / frames;
        check(perFrame == 0, "steady-state update() allocates " + perFrame + " bytes/frame (900 particles, walking)");

        // allocation while morphing between already-cached formations
        c.formation = "cube"; sys.update(1f / 60f, s); c.formation = "human"; sys.update(1f / 60f, s); // warm the cache
        long m0 = mx.getThreadAllocatedBytes(tid);
        for (int i = 0; i < 600; i++) { if (i % 150 == 0) c.formation = (i / 150) % 2 == 0 ? "cube" : "human"; sys.update(1f / 60f, s); }
        long morphPerFrame = (mx.getThreadAllocatedBytes(tid) - m0) / 600;
        check(morphPerFrame == 0, "morphing between cached formations allocates " + morphPerFrame + " bytes/frame");

        for (int cnt : new int[] {900, 4096}) {
            ParticleConfig pc = new ParticleConfig();
            pc.formation = "human"; pc.baseParticles = cnt; pc.density = 1f;
            AdaptiveParticleSystem ps = new AdaptiveParticleSystem(pc, 14);
            PlayerSnapshot q = snap(); q.vx = 4.3f;
            for (int i = 0; i < 2000; i++) { q.x += 0.07; ps.update(1f / 60f, q); }
            int n = 5000;
            long t0 = System.nanoTime();
            for (int i = 0; i < n; i++) { q.x += 0.07; ps.update(1f / 60f, q); }
            double us = (System.nanoTime() - t0) / 1000.0 / n;
            System.out.printf("  INFO  %d particles: %.1f us per update (%.2f%% of a 60 fps frame)%n", cnt, us, us / 166.67);
            check(us < 4000, cnt + " particles update in under 4 ms");
        }

        // multiplayer: 40 other players at LOD 0.3
        AdaptiveParticleSystem[] crowd = new AdaptiveParticleSystem[40];
        PlayerSnapshot q = snap(); q.vx = 4.3f;
        for (int i = 0; i < crowd.length; i++) {
            ParticleConfig pc = new ParticleConfig();
            crowd[i] = new AdaptiveParticleSystem(pc, 100 + i);
            crowd[i].setDetail(0.3f);
        }
        for (int f = 0; f < 600; f++) for (AdaptiveParticleSystem a : crowd) a.update(1f / 60f, q);
        long t0 = System.nanoTime();
        int n = 600;
        for (int f = 0; f < n; f++) for (AdaptiveParticleSystem a : crowd) a.update(1f / 60f, q);
        double ms = (System.nanoTime() - t0) / 1e6 / n;
        System.out.printf("  INFO  40 remote players @ LOD 0.3 (270 particles each): %.2f ms per frame total%n", ms);
        check(ms < 8, "40 remote players cost under 8 ms per frame");
    }
}
