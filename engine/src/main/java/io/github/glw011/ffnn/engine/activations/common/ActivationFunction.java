package src.network.components.activations.common;

public abstract class ActivationFunction {
    public abstract double[] apply(double[] preActivs);

    public abstract double[] derivative(double[] activations);
}
