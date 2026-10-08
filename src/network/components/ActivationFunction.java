package src.network.components;

import java.util.function.Function;

public abstract class ActivationFunction {
    ActivFunction funType;
    Function<double[], double[]> fun;
    Function<double[], double[]> deriv;

    
}
