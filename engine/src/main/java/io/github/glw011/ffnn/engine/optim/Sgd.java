package io.github.glw011.ffnn.engine.optim;

/** Plain stochastic gradient descent: {@code w -= learningRate * grad}. */
public final class Sgd implements Optimizer {
    public static final String ID = "sgd";

    @Override public String id() { return ID; }

    @Override
    public void update(int layer, double[][] weights, double[] biases,
                       double[][] weightGrads, double[] biasGrads, double learningRate) {
        for (int i = 0; i < weights.length; i++) {
            double[] w = weights[i];
            double[] g = weightGrads[i];
            for (int j = 0; j < w.length; j++) w[j] -= learningRate * g[j];
            biases[i] -= learningRate * biasGrads[i];
        }
    }
}
