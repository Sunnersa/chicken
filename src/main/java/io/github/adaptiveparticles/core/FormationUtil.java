package io.github.adaptiveparticles.core;

/** Helpers shared by the built-in formations. */
final class FormationUtil {
    private FormationUtil() {}

    private static final double R2_A = 0.7548776662466927;
    private static final double R2_B = 0.5698402909980532;

    /** First coordinate of the R2 low-discrepancy sequence for index k (+ per-surface offset). */
    static double r2u(int k, int offset) {
        double v = 0.5 + (k + (double) offset) * R2_A;
        return v - Math.floor(v);
    }

    static double r2v(int k, int offset) {
        double v = 0.5 + (k + (double) offset) * R2_B;
        return v - Math.floor(v);
    }

    /**
     * Splits {@code total} into integer shares proportional to {@code weights} (largest remainder
     * method), so the shares always add up to exactly {@code total}.
     */
    static void allocate(double[] weights, int total, int[] out) {
        double sum = 0;
        for (double w : weights) sum += w;
        int assigned = 0;
        double[] rem = new double[weights.length];
        for (int i = 0; i < weights.length; i++) {
            double exact = sum > 0 ? weights[i] / sum * total : 0;
            out[i] = (int) Math.floor(exact);
            rem[i] = exact - out[i];
            assigned += out[i];
        }
        while (assigned < total) {
            int best = 0;
            for (int i = 1; i < rem.length; i++) if (rem[i] > rem[best]) best = i;
            out[best]++;
            rem[best] = -1;
            assigned++;
        }
    }
}
