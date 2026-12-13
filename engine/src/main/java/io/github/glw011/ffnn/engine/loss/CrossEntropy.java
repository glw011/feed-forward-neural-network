package io.github.glw011.ffnn.engine.loss;

import io.github.glw011.ffnn.engine.activation.Activation;
import io.github.glw011.ffnn.engine.activation.Softmax;

/**
 * Categorical cross-entropy: {@code -sum(t * log(a))}. Combined with softmax, the gradient with
 * respect to the pre-activations is simply {@code a - t}.
 */
public final class CrossEntropy implements Loss {
    public static final String ID = "cross_entropy";
    public static final CrossEntropy INSTANCE = new CrossEntropy();

    /** Smallest probability used inside log() so a 0 output doesn't give infinite loss. */
    static final double EPSILON = 1e-12;

    private CrossEntropy() {}

    @Override public String id() { return ID; }

    @Override
    public double value(double[] output, double[] target) {
        double loss = 0.0;
        for (int i = 0; i < output.length; i++) {
            if (target[i] != 0.0) loss -= target[i] * Math.log(Math.max(output[i], EPSILON));
        }
        return loss;
    }

    @Override
    public void gradient(double[] output, double[] target, double[] gradOutput) {
        for (int i = 0; i < output.length; i++) gradOutput[i] = -target[i] / Math.max(output[i], EPSILON);
    }

    @Override
    public boolean fusesWith(Activation outputActivation) {
        return Softmax.ID.equals(outputActivation.id());
    }

    @Override
    public void fusedGradient(double[] output, double[] target, double[] gradZ) {
        for (int i = 0; i < output.length; i++) gradZ[i] = output[i] - target[i];
    }
}
