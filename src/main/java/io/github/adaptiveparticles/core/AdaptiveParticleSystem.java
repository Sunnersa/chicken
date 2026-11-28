package io.github.adaptiveparticles.core;

/**
 * The particle swarm of ONE player. Create one per player, call {@link #update} once per rendered frame
 * and draw {@link #renderCount()} cubes from the render arrays.
 *
 * <h2>Design</h2>
 * <ul>
 *   <li>Particle state lives in the player-local frame, so following the player costs nothing and
 *       cannot lag; only changes of pose or formation are smoothed.</li>
 *   <li>Each particle is a critically-ish damped spring chasing "its" point of the current formation.
 *       Switching formation changes the goals with a per-particle random delay, which gives the
 *       animated morph; optional swirl bends the paths into arcs.</li>
 *   <li>All storage is preallocated struct-of-arrays; {@link #update} allocates nothing (verified by a
 *       test). Formation point sets are generated once and shared through {@link FormationCache}.</li>
 * </ul>
 *
 * <p>Render-thread only. Positions in the render arrays are relative to the player's feet position
 * ({@link PlayerSnapshot#x}, {@code y}, {@code z}) in world axes.
 */
public final class AdaptiveParticleSystem {
    private static final float MAX_DT = 0.1f;
    private static final float SUBSTEP = 1f / 90f;
    private static final float TWO_PI = (float) (2 * Math.PI);
    private static final float DEG2RAD = (float) (Math.PI / 180.0);

    private final ParticleConfig cfg;
    private final ColorSource colors = new ColorSource();
    private final int capacity;
    private final int seed;

    // ---- per-particle simulation state (local frame)
    private final float[] px, py, pz, vx, vy, vz;
    private final float[] cr, cg, cb;      // current color 0..255, negative = uninitialised
    private final float[] tcr, tcg, tcb;   // target color for the current formation
    private final double[] switchAt;       // time at which particle i starts using the current formation
    // ---- per-particle constants
    private final float[] sizeJ, wobPhase, wobFreq, omegaJ, trailK, swirlSign, delayR;
    // ---- render output
    private final float[] rx, ry, rz, rsize;
    private final int[] rargb;

    private int active;
    private int renderCount;
    private double time;

    private FormationPoints cur, prev;
    private FormationGenerator curGen, prevGen;
    private double morphEnd;
    private int lastColorVersion = -1;
    private ColorMode lastMode;
    private int lastPrimary, lastSecondary;
    private float lastCube = Float.NaN, lastSphere = Float.NaN;
    private boolean lastSlim;
    private boolean colorsDirty = true;

    private final FormationParams params = new FormationParams();
    private int paramsVersion;
    // Tiny per-system cache so switching between already-visited formations never builds a cache key string.
    private static final int LOCAL_CACHE = 8;
    private final FormationGenerator[] lcGen = new FormationGenerator[LOCAL_CACHE];
    private final int[] lcCount = new int[LOCAL_CACHE], lcParams = new int[LOCAL_CACHE];
    private final FormationPoints[] lcPts = new FormationPoints[LOCAL_CACHE];
    private int lcNext;
    private HumanModel model = HumanModel.of(false);
    private final Pose pose = new Pose();
    private PlayerState state = PlayerState.IDLE;
    private float hSpeed, smVx, smVy, smVz;
    private float alpha = 1f;
    private float detail = 1f;

    // ---- per-frame scratch (fields, to avoid allocation)
    private final float[] partCos = new float[BodyPart.COUNT], partSin = new float[BodyPart.COUNT];
    private float headYawC, headYawS, spreadC, spreadS, pitchC, pitchS, legPitchC, legPitchS, hipY;
    private float curSpinC = 1, curSpinS, prevSpinC = 1, prevSpinS;
    private float tx, ty, tz;

    public AdaptiveParticleSystem(ParticleConfig config) {
        this(config, 0);
    }

    /** @param seed varies the random look between players (use e.g. the UUID hash) */
    public AdaptiveParticleSystem(ParticleConfig config, int seed) {
        this.cfg = config;
        this.seed = seed;
        this.capacity = Math.max(64, Math.min(config.maxParticles, 16384));
        int n = capacity;
        px = new float[n]; py = new float[n]; pz = new float[n];
        vx = new float[n]; vy = new float[n]; vz = new float[n];
        cr = new float[n]; cg = new float[n]; cb = new float[n];
        tcr = new float[n]; tcg = new float[n]; tcb = new float[n];
        switchAt = new double[n];
        sizeJ = new float[n]; wobPhase = new float[n]; wobFreq = new float[n]; omegaJ = new float[n];
        trailK = new float[n]; swirlSign = new float[n]; delayR = new float[n];
        rx = new float[n]; ry = new float[n]; rz = new float[n]; rsize = new float[n];
        rargb = new int[n];
        for (int i = 0; i < n; i++) {
            int h = i * 31 + seed * 0x632BE5AB;
            sizeJ[i] = 0.8f + 0.4f * Hash.unit(h, 1);
            wobPhase[i] = TWO_PI * Hash.unit(h, 2);
            wobFreq[i] = 1.5f + 1.5f * Hash.unit(h, 3);
            omegaJ[i] = 0.85f + 0.3f * Hash.unit(h, 4);
            trailK[i] = 0.2f + 0.8f * Hash.unit(h, 5);
            swirlSign[i] = Hash.unit(h, 6) < 0.5f ? -1f : 1f;
            delayR[i] = Hash.unit(h, 7);
        }
    }

    // ------------------------------------------------------------------ public API

    public ColorSource colors() { return colors; }
    public PlayerState state() { return state; }
    public String activeFormationId() { return curGen == null ? "" : curGen.id(); }
    public int capacity() { return capacity; }

    /** Level of detail multiplier on the particle count (1 = full). Use less for distant players. */
    public void setDetail(float detail) { this.detail = Math.max(0.05f, Math.min(1f, detail)); }

    /** Number of particles to draw this frame (0 while fully faded out). */
    public int renderCount() { return alpha < 0.01f ? 0 : renderCount; }

    /** Read-only render arrays; valid for indices below {@link #renderCount()}. */
    public float[] renderX() { return rx; }
    public float[] renderY() { return ry; }
    public float[] renderZ() { return rz; }
    /** Edge length of each particle cube in blocks. */
    public float[] renderSize() { return rsize; }
    /** 0xAARRGGBB color of each particle. */
    public int[] renderArgb() { return rargb; }

    /**
     * Advances the simulation and refreshes the render arrays.
     *
     * @param dt seconds since the previous call (clamped to 0.1)
     */
    public void update(float dt, PlayerSnapshot s) {
        dt = dt < 0f ? 0f : Math.min(dt, MAX_DT);
        time += dt;

        float hs = (float) Math.sqrt(s.vx * s.vx + s.vz * s.vz);
        state = StateResolver.resolve(s);
        hSpeed += (hs - hSpeed) * (1f - (float) Math.exp(-10f * dt));
        float kv = 1f - (float) Math.exp(-6f * dt);
        smVx += (s.vx - smVx) * kv;
        smVy += (s.vy - smVy) * kv;
        smVz += (s.vz - smVz) * kv;

        float targetAlpha = (s.invisible || !cfg.enabled) ? 0f : 1f;
        alpha += (targetAlpha - alpha) * (1f - (float) Math.exp(-8f * dt));
        if (targetAlpha == 0f && alpha < 0.003f) {
            alpha = 0f;
            renderCount = 0;
            return;
        }

        syncFormation(s);
        pose.update(state, s, hSpeed, cfg, dt, time);
        preparePose();
        refreshColors();
        simulate(dt, s);
    }

    // ------------------------------------------------------------------ formation management

    private void syncFormation(PlayerSnapshot s) {
        String wantId = "auto".equals(cfg.formation) ? cfg.stateFormation[state.ordinal()] : cfg.formation;
        FormationGenerator gen = FormationRegistry.getOrDefault(wantId);
        int wantCount = cfg.particleCountFor(detail, capacity);

        boolean paramsChanged = cfg.cubeSize != lastCube || cfg.sphereRadius != lastSphere || s.slimArms != lastSlim;
        if (paramsChanged) {
            lastCube = cfg.cubeSize;
            lastSphere = cfg.sphereRadius;
            lastSlim = s.slimArms;
            params.cubeSize = lastCube;
            params.sphereRadius = lastSphere;
            params.slimArms = lastSlim;
            model = HumanModel.of(lastSlim);
            paramsVersion++;
        }

        if (cur == null || wantCount != active || paramsChanged) {
            rebuild(gen, wantCount);
        } else if (gen != curGen) {
            startMorph(gen);
        }
        if (prev != null && time > morphEnd) {
            prev = null;
            prevGen = null;
        }
    }

    /** First build, density change or geometry change: new point set, no staggered morph. */
    private void rebuild(FormationGenerator gen, int count) {
        int old = active;
        active = count;
        for (int i = old; i < count; i++) spawn(i);
        cur = pointsFor(gen, count);
        curGen = gen;
        prev = null;
        prevGen = null;
        for (int i = 0; i < count; i++) switchAt[i] = -1e9;
        colorsDirty = true;
    }

    private void startMorph(FormationGenerator gen) {
        FormationPoints pts = pointsFor(gen, active);
        prev = cur;
        prevGen = curGen;
        cur = pts;
        curGen = gen;
        float stagger = 0.45f / cfg.animationSpeed;
        for (int i = 0; i < active; i++) switchAt[i] = time + stagger * delayR[i];
        morphEnd = time + stagger + 0.05;
        colorsDirty = true;
    }

    /** Allocation-free lookup for recently used point sets; falls back to the shared cache on a miss. */
    private FormationPoints pointsFor(FormationGenerator gen, int count) {
        for (int i = 0; i < LOCAL_CACHE; i++) {
            if (lcGen[i] == gen && lcCount[i] == count && lcParams[i] == paramsVersion && lcPts[i] != null) return lcPts[i];
        }
        FormationPoints pts = FormationCache.get(gen, count, params);
        lcGen[lcNext] = gen; lcCount[lcNext] = count; lcParams[lcNext] = paramsVersion; lcPts[lcNext] = pts;
        lcNext = (lcNext + 1) % LOCAL_CACHE;
        return pts;
    }

    private void spawn(int i) {
        int h = i * 131 + seed;
        px[i] = (Hash.unit(h, 11) - 0.5f) * 0.3f;
        py[i] = 0.9f + (Hash.unit(h, 12) - 0.5f) * 0.3f;
        pz[i] = (Hash.unit(h, 13) - 0.5f) * 0.3f;
        vx[i] = (Hash.unit(h, 14) - 0.5f) * 3f;
        vy[i] = (Hash.unit(h, 15) - 0.2f) * 3f;
        vz[i] = (Hash.unit(h, 16) - 0.5f) * 3f;
        cr[i] = -1f;
    }

    private void refreshColors() {
        ColorSource c = colors;
        if (c.mode != cfg.colorMode || c.primary != cfg.primaryColor || c.secondary != cfg.secondaryColor) {
            c.mode = cfg.colorMode;
            c.primary = cfg.primaryColor;
            c.secondary = cfg.secondaryColor;
            colorsDirty = true;
        }
        if (c.version() != lastColorVersion) {
            lastColorVersion = c.version();
            colorsDirty = true;
        }
        if (!colorsDirty) return;
        colorsDirty = false;
        for (int i = 0; i < active; i++) {
            int argb = c.colorFor(cur, i);
            tcr[i] = (argb >> 16) & 255;
            tcg[i] = (argb >> 8) & 255;
            tcb[i] = argb & 255;
        }
    }

    // ------------------------------------------------------------------ pose + targets

    private void preparePose() {
        float a;
        a = pose.headPitch;
        partCos[BodyPart.HEAD] = (float) Math.cos(a); partSin[BodyPart.HEAD] = (float) Math.sin(a);
        a = pose.armR;
        partCos[BodyPart.RIGHT_ARM] = (float) Math.cos(a); partSin[BodyPart.RIGHT_ARM] = (float) Math.sin(a);
        a = pose.armL;
        partCos[BodyPart.LEFT_ARM] = (float) Math.cos(a); partSin[BodyPart.LEFT_ARM] = (float) Math.sin(a);
        a = pose.legR;
        partCos[BodyPart.RIGHT_LEG] = (float) Math.cos(a); partSin[BodyPart.RIGHT_LEG] = (float) Math.sin(a);
        a = pose.legL;
        partCos[BodyPart.LEFT_LEG] = (float) Math.cos(a); partSin[BodyPart.LEFT_LEG] = (float) Math.sin(a);
        headYawC = (float) Math.cos(pose.headYaw); headYawS = (float) Math.sin(pose.headYaw);
        spreadC = (float) Math.cos(pose.armSpread); spreadS = (float) Math.sin(pose.armSpread);
        pitchC = (float) Math.cos(pose.bodyPitch); pitchS = (float) Math.sin(pose.bodyPitch);
        float legPitch = pose.bodyPitch * (1f - pose.squat);
        legPitchC = (float) Math.cos(legPitch); legPitchS = (float) Math.sin(legPitch);
        hipY = model.pivotY[BodyPart.RIGHT_LEG];

        float ang = (float) ((curGen.spinRate() * time) % TWO_PI);
        curSpinC = (float) Math.cos(ang); curSpinS = (float) Math.sin(ang);
        if (prevGen != null) {
            ang = (float) ((prevGen.spinRate() * time) % TWO_PI);
            prevSpinC = (float) Math.cos(ang); prevSpinS = (float) Math.sin(ang);
        }
    }

    /** Writes the posed goal position of point {@code i} into {@link #tx}, {@link #ty}, {@link #tz}. */
    private void computeTarget(FormationPoints pts, FormationGenerator gen, boolean isPrev, int i) {
        float x = pts.x[i], y = pts.y[i], z = pts.z[i];
        float sc = pose.scale;
        if (gen.articulated()) {
            int part = pts.part[i];
            float c, s, dx, dy, dz;
            switch (part) {
                case BodyPart.HEAD: {
                    float pivY = model.pivotY[BodyPart.HEAD];
                    c = partCos[BodyPart.HEAD]; s = partSin[BodyPart.HEAD];
                    dy = y - pivY; dz = z;
                    y = pivY + dy * c - dz * s;
                    z = dy * s + dz * c;
                    float nx = x * headYawC - z * headYawS;
                    z = x * headYawS + z * headYawC;
                    x = nx;
                    break;
                }
                case BodyPart.RIGHT_ARM:
                case BodyPart.LEFT_ARM: {
                    float pivX = model.pivotX[part], pivY = model.pivotY[part];
                    // 1) roll outwards while the arm still hangs down, 2) then swing it forwards/up about the shoulder
                    dx = x - pivX; dy = y - pivY;
                    if (part == BodyPart.LEFT_ARM) {
                        x = pivX + dx * spreadC - dy * spreadS;
                        y = pivY + dx * spreadS + dy * spreadC;
                    } else {
                        x = pivX + dx * spreadC + dy * spreadS;
                        y = pivY - dx * spreadS + dy * spreadC;
                    }
                    c = partCos[part]; s = partSin[part];
                    dy = y - pivY; dz = z;
                    y = pivY + dy * c - dz * s;
                    z = dy * s + dz * c;
                    break;
                }
                case BodyPart.RIGHT_LEG:
                case BodyPart.LEFT_LEG: {
                    // knee-bend approximation: shorten the leg so the feet stay on the ground while crouching
                    float f = 1f - pose.squat * pose.bodyDrop / hipY;
                    float pivY = model.pivotY[part] * f;
                    y *= f;
                    c = partCos[part]; s = partSin[part];
                    dy = y - pivY; dz = z;
                    y = pivY + dy * c - dz * s;
                    z = dy * s + dz * c;
                    break;
                }
                default:
                    break;
            }
            // whole-body lean about the hips, then lowering. Legs follow only as far as they are not planted.
            boolean leg = part == BodyPart.RIGHT_LEG || part == BodyPart.LEFT_LEG;
            float lc = leg ? legPitchC : pitchC, ls = leg ? legPitchS : pitchS;
            dy = y - hipY; dz = z;
            y = hipY + dy * lc - dz * ls;
            z = dy * ls + dz * lc;
            y -= leg ? pose.bodyDrop * (1f - pose.squat) : pose.bodyDrop;
        } else if (Effect.has(cfg.effects, Effect.IDLE_BREATHING)) {
            y += 0.02f * (float) Math.sin(time * 1.5);
        }
        // breathing scale about the body centre
        y = 0.9f + (y - 0.9f) * sc;
        x *= sc;
        z *= sc;
        // spin of the formation
        float sc2 = isPrev ? prevSpinC : curSpinC, ss = isPrev ? prevSpinS : curSpinS;
        if (ss != 0f) {
            float nx = x * sc2 - z * ss;
            z = x * ss + z * sc2;
            x = nx;
        }
        tx = x; ty = y; tz = z;
    }

    // ------------------------------------------------------------------ simulation + output

    private void simulate(float dt, PlayerSnapshot s) {
        final int n = active;
        final float speed = cfg.speed;
        final float omegaTrack = Math.min(80f, 24f * speed);
        final float omegaMorph = Math.min(80f, 7f * speed * cfg.animationSpeed);
        final float morphDur = 1.4f / cfg.animationSpeed;
        final boolean swirl = Effect.has(cfg.effects, Effect.MORPH_SWIRL);
        final boolean wobble = Effect.has(cfg.effects, Effect.IDLE_BREATHING);
        final boolean trail = Effect.has(cfg.effects, Effect.MOTION_TRAIL);
        final float colorK = 1f - (float) Math.exp(-5f * cfg.animationSpeed * dt);
        final int steps = dt <= 0f ? 0 : (int) Math.ceil(dt / SUBSTEP);
        final float h = steps == 0 ? 0f : dt / steps;

        final float yaw = s.bodyYawDeg * DEG2RAD;
        final float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw);
        final float loose = wobble ? curGen.looseness() : 0f;
        final float trailLag = trail ? cfg.trailLength * curGen.trailFactor() : 0f;
        final int a8 = (int) (alpha * 255f + 0.5f);

        for (int i = 0; i < n; i++) {
            boolean pending = prev != null && time < switchAt[i];
            if (pending) computeTarget(prev, prevGen, true, i);
            else computeTarget(cur, curGen, false, i);
            final float gx = tx, gy = ty, gz = tz;

            boolean morphing = !pending && time < switchAt[i] + morphDur;
            final float omega = (morphing ? omegaMorph : omegaTrack) * omegaJ[i];
            final float zeta = morphing ? 0.55f : 0.9f;
            final float k = omega * omega, c = 2f * zeta * omega;
            final float swirlK = (swirl && morphing) ? 0.35f * k * swirlSign[i] : 0f;

            float x = px[i], y = py[i], z = pz[i], ux = vx[i], uy = vy[i], uz = vz[i];
            for (int st = 0; st < steps; st++) {
                float dx = gx - x, dy = gy - y, dz = gz - z;
                ux += (k * dx - c * ux + swirlK * dz) * h;
                uy += (k * dy - c * uy) * h;
                uz += (k * dz - c * uz - swirlK * dx) * h;
                x += ux * h; y += uy * h; z += uz * h;
            }
            if (!(Math.abs(x) < 16f && Math.abs(y) < 16f && Math.abs(z) < 16f)) { // also catches NaN
                x = gx; y = gy; z = gz; ux = 0f; uy = 0f; uz = 0f;
            }
            px[i] = x; py[i] = y; pz[i] = z; vx[i] = ux; vy[i] = uy; vz[i] = uz;

            // color: snap when new, otherwise ease toward the target once this particle has switched
            if (cr[i] < 0f) {
                cr[i] = tcr[i]; cg[i] = tcg[i]; cb[i] = tcb[i];
            } else if (!pending) {
                cr[i] += (tcr[i] - cr[i]) * colorK;
                cg[i] += (tcg[i] - cg[i]) * colorK;
                cb[i] += (tcb[i] - cb[i]) * colorK;
            }

            // render position: local -> world axes, wobble and trail applied here (not in the spring)
            float lx = x, ly = y, lz = z;
            if (loose > 0f) {
                double a = time * wobFreq[i] + wobPhase[i];
                lx += loose * (float) Math.sin(a);
                ly += loose * (float) Math.sin(a * 1.31 + 1.7);
                lz += loose * (float) Math.cos(a * 0.77);
            }
            float wx = lx * cy - lz * sy;
            float wz = lx * sy + lz * cy;
            if (trailLag > 0f) {
                float t = trailLag * trailK[i];
                wx -= smVx * t;
                ly -= smVy * t * 0.5f;
                wz -= smVz * t;
            }
            rx[i] = wx; ry[i] = ly; rz[i] = wz;
            rsize[i] = cfg.particleSize * sizeJ[i] * alpha;
            rargb[i] = (a8 << 24) | (clamp255(cr[i]) << 16) | (clamp255(cg[i]) << 8) | clamp255(cb[i]);
        }
        renderCount = n;
    }

    private static int clamp255(float v) {
        int i = (int) (v + 0.5f);
        return i < 0 ? 0 : Math.min(i, 255);
    }

    // ------------------------------------------------------------------ test hooks

    /** Largest distance between any particle and its current goal (for tests). */
    double debugMaxError() {
        double max = 0;
        for (int i = 0; i < active; i++) {
            boolean pending = prev != null && time < switchAt[i];
            if (pending) computeTarget(prev, prevGen, true, i);
            else computeTarget(cur, curGen, false, i);
            double dx = tx - px[i], dy = ty - py[i], dz = tz - pz[i];
            max = Math.max(max, Math.sqrt(dx * dx + dy * dy + dz * dz));
        }
        return max;
    }

    /** Local-frame state of particle i as {x,y,z} (for tests). */
    float[] debugLocal(int i) {
        return new float[] {px[i], py[i], pz[i]};
    }

    int activeCount() {
        return active;
    }

    Pose debugPose() {
        return pose;
    }
}
