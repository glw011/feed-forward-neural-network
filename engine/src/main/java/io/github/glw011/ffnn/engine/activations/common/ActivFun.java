package io.github.glw011.ffnn.engine.activations.common;

public interface ActivFun {
    double[] apply(double[] preActivs);
    double[] derivative(double[] activations);
    double loss(double[] logits, double[] target);
}
