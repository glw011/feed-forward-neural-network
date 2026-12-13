package io.github.glw011.ffnn.engine.activation;

/**
 * Softmax: turns a layer's outputs into probabilities that sum to 1. Used for the output layer.
 * Numerically stable (subtracts the maximum before exponentiating).
 */
public final class Softmax implements Activation {
    public static final String ID = "softmax";
    public static final Softmax INSTANCE = new Softmax();

    private Softmax() {}

    @Override public String id() { return ID; }

    @Override
    public void apply(double[] z, double[] out) {
        double max = Double.NEGATIVE_INFINITY;
        for (double v : z) if (v > max) max = v;
        double sum = 0.0;
        for (int i = 0; i < z.length; i++) {
            out[i] = Math.exp(z[i] - max);
            sum += out[i];
        }
        for (int i = 0; i < z.length; i++) out[i] /= sum;
    }

    /** Full Jacobian-vector product: {@code gradZ[i] = a[i] * (gradA[i] - sum_j gradA[j] * a[j])}. */
    @Override
    public void backward(double[] z, double[] a, double[] gradA, double[] gradZ) {
        double dot = 0.0;
        for (int j = 0; j < a.length; j++) dot += gradA[j] * a[j];
        for (int i = 0; i < a.length; i++) gradZ[i] = a[i] * (gradA[i] - dot);
    }
}
