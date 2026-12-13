package io.github.glw011.ffnn.engine.activation;

/** Rectified linear unit: {@code max(0, z)}. Used for hidden layers. */
public final class Relu implements Activation {
    public static final String ID = "relu";
    public static final Relu INSTANCE = new Relu();

    private Relu() {}

    @Override public String id() { return ID; }

    @Override
    public void apply(double[] z, double[] out) {
        for (int i = 0; i < z.length; i++) out[i] = z[i] > 0 ? z[i] : 0.0;
    }

    @Override
    public void backward(double[] z, double[] a, double[] gradA, double[] gradZ) {
        for (int i = 0; i < z.length; i++) gradZ[i] = z[i] > 0 ? gradA[i] : 0.0;
    }
}
