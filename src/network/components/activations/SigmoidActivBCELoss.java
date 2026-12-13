package src.network.components.activations;

import src.network.components.activations.common.ActivFun;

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
    public double loss(double[] logits, double[] target) {
        /* TODO */
        return target;
    }
}
