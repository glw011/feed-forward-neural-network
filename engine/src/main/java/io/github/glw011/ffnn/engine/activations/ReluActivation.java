package src.network.components.activations;

import src.network.components.activations.common.ActivFun;

public class ReluActivation implements ActivFun {
    @Override
    public double[] apply(double[] preActivs) {
        double[] activations = new double[preActivs.length];
        for(int i=0; i < preActivs.length; i++) {
            activations[i] = Math.max(0, preActivs[i]);
        }

        return activations;
    }

    @Override
    public double[] derivative(double[] activations) {
        double[] deriv = new double[activations.length];
        for(int i=0; i < activations.length; i++) {
            deriv[i] = activations[i] > 0.f ? 1.f : 0.f;
        }

        return deriv;
    }

    @Override
    public double[] loss(double[] logits, double[] target) {
        /* TODO */
        return target;
    }
}
