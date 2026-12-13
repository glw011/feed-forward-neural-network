package io.github.glw011.ffnn.engine.activation;

/** Logistic sigmoid: {@code 1 / (1 + e^-z)}. */
public final class Sigmoid implements Activation {
    public static final String ID = "sigmoid";
    public static final Sigmoid INSTANCE = new Sigmoid();

    private Sigmoid() {}

    @Override public String id() { return ID; }

    @Override
    public void apply(double[] z, double[] out) {
        for (int i = 0; i < z.length; i++) {
            // two branches keep exp() from overflowing for large |z|
            if (z[i] >= 0) {
                out[i] = 1.0 / (1.0 + Math.exp(-z[i]));
            } else {
                double e = Math.exp(z[i]);
                out[i] = e / (1.0 + e);
            }
        }
    }

    @Override
    public void backward(double[] z, double[] a, double[] gradA, double[] gradZ) {
        for (int i = 0; i < z.length; i++) gradZ[i] = gradA[i] * a[i] * (1.0 - a[i]);
    }
}
