package io.github.glw011.ffnn.engine.components;

import io.github.glw011.ffnn.engine.util.NNMath;
import io.github.glw011.ffnn.engine.activations.*;
import io.github.glw011.ffnn.engine.activations.common.ActivFun;

public class Layer2 {
    int prevLayerSize;
    int size;

    double[][] weights;
    double[] biases;

    double[] activations;

    ActivFunType activFunType;
    ActivFun activFun;
    
    public Layer2(int size, int prevLayerSize, ActivFunType activFun) {
        this.prevLayerSize = prevLayerSize;
        this.size = size;
        this.biases = new double[size];
        this.weights = new double[size][prevLayerSize];
        
        this.activations = new double[size];

        this.activFunType = activFun;
        this.activFun = activFun.function();
    }

    public int size() {return this.size;}
    public int prevLayerSize() {return this.prevLayerSize;}

    public double[][] weights() {return this.weights;}
    public double[] bias() {return this.biases;}

    public double[] activations() {return this.activations;}

    /* TODO: not implemented yet */
    public void adjustPrevLayerSize(int newPrevLayerSize) {}

    public void setWeightsBiases(double[][] weights, double[] biases) {
        this.weights = weights;
        this.biases = biases;
    }

    public double[] computeActivations(double[] prevLayerActivs) {
        return this.activFun.apply(this.computePreActivations(prevLayerActivs));
    }

    public double activationDerivativeVal(double activationVal) {
        /* TODO not implemented yet (should assign lambda in constructor at same time as activFun) */
        return activationVal;
    }

    private double[] computePreActivations(double[] prevLayerActivs) {
        double[] z = new double[this.size];
        
        // compute the pre activations
        for(int i=0; i < this.size; i++) {
            z[i] = NNMath.vDot(this.weights[i], prevLayerActivs) + this.biases[i];
        }

        return z;
    }
}
