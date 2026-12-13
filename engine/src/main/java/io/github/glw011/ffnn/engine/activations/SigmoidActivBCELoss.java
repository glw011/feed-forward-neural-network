package io.github.glw011.ffnn.engine.activations;

import io.github.glw011.ffnn.engine.activations.common.ActivFun;

public class SigmoidActivBCELoss implements ActivFun {
    @Override 
    public double[] apply(double[] preActivs) {
        double[] activations = new double[preActivs.length];
        for(int i=0; i < preActivs.length; i++)
            activations[i] = 1.f / (1.f + (double) Math.exp(-preActivs[i]));

        return activations;
    }

    @Override 
    public double[] derivative(double[] activations) {
        double[] deriv = new double[activations.length];
        for(int i=0; i < activations.length; i++)
            deriv[i] = activations[i] * (1.f - activations[i]);

        return deriv;
    }

    @Override
    public double loss(double[] activations, double[] target) {
        // binary cross-entropy, clamped to avoid log(0)
        double eps = 1e-12;
        double loss = 0.0;
        for(int i=0; i < activations.length; i++) {
            double a = Math.min(Math.max(activations[i], eps), 1.0 - eps);
            loss -= target[i] * Math.log(a) + (1.0 - target[i]) * Math.log(1.0 - a);
        }
        return loss;
    }
}
