package io.github.glw011.ffnn.engine.activations;

import io.github.glw011.ffnn.engine.activations.common.ActivFun;

public class SoftmaxCCE implements ActivFun {
    @Override 
    public double[] apply(double[] preActivs) {
        double[] distribution = new double[preActivs.length];
        double wtdSum = 0.f;
        
        // find max val
        double zMax = preActivs[0];
        for(int i=0; i < preActivs.length; i++)
            if(preActivs[i] > zMax) zMax = preActivs[i];

        // subtract max from each logit (helps avoid error caused by large numbers)
        for(int i=0; i < preActivs.length; i++) {
            distribution[i] = Math.exp(preActivs[i] - zMax);
            wtdSum += distribution[i];
        }
        
        for(int i=0; i < preActivs.length; i++) distribution[i] /= wtdSum;
        
        return distribution;
    }

    @Override 
    public double[] derivative(double[] activations) {
        return null;
    }

    @Override
    public double loss(double[] activsOut, double[] target) {
        double loss = 0.f;

        for(int i=0; i < activsOut.length; i++) {
            loss -= target[i] * Math.log(activsOut[i]);
        }

        return loss;
    }

    public double[] lossGradients(double[] activations, double[] target) {
        double[] grads = new double[activations.length];
        for(int i=0; i < activations.length; i++) {
            grads[i] = activations[i] - target[i];
        }

        return grads;
    }
}
