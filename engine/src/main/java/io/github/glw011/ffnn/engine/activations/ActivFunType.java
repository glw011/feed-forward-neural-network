package io.github.glw011.ffnn.engine.activations;

import io.github.glw011.ffnn.engine.activations.common.ActivFun;

public enum ActivFunType {
    SIGMOID(new SigmoidActivBCELoss()),
    RELU(new ReluActivation()),
    SOFTMAX(new SoftmaxCCE()),
    ;

    private final ActivFun function;

    ActivFunType(ActivFun f) {
        this.function = f;
    }

    public ActivFun function() {return this.function;}
}
