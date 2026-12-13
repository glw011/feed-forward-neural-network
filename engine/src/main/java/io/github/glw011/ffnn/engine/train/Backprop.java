package io.github.glw011.ffnn.engine.train;

import io.github.glw011.ffnn.engine.activation.Activation;
import io.github.glw011.ffnn.engine.loss.Loss;
import io.github.glw011.ffnn.engine.model.DenseLayer;
import io.github.glw011.ffnn.engine.model.Network;

/**
 * Back-propagation: computes how much each weight and bias contributed to the loss for one sample
 * and adds it to a {@link Gradients}. Holds scratch buffers sized for one network, so create one
 * per network and don't share it between threads.
 */
public final class Backprop {
    private final Network network;
    private final double[][] gradZ;   // [layer][neuron]: loss gradient w.r.t. pre-activations
    private final double[][] gradA;   // [layer][neuron]: loss gradient w.r.t. activations

    public Backprop(Network network) {
        this.network = network;
        int layers = network.layerCount();
        gradZ = new double[layers][];
        gradA = new double[layers][];
        for (int l = 0; l < layers; l++) {
            gradZ[l] = new double[network.layer(l).size()];
            gradA[l] = new double[network.layer(l).size()];
        }
    }

    /**
     * Runs the network on {@code input}, adds this sample's gradients to {@code grads}, and returns
     * the network's output for the sample (an internal buffer, valid until the next call).
     */
    public double[] accumulate(double[] input, double[] target, Gradients grads) {
        double[] output = network.forward(input);
        int last = network.layerCount() - 1;

        // 1. gradient at the output layer's pre-activations
        DenseLayer out = network.outputLayer();
        Loss loss = network.loss();
        if (loss.fusesWith(out.activation())) {
            loss.fusedGradient(output, target, gradZ[last]);
        } else {
            loss.gradient(output, target, gradA[last]);
            out.activation().backward(out.preActivations(), out.activations(), gradA[last], gradZ[last]);
        }

        // 2. walk backwards through the layers
        for (int l = last; l >= 0; l--) {
            DenseLayer layer = network.layer(l);
            double[] layerInput = l == 0 ? input : network.layer(l - 1).activations();
            double[] dz = gradZ[l];
            double[][] w = layer.weights();
            double[][] gw = grads.weights[l];
            double[] gb = grads.biases[l];

            for (int i = 0; i < dz.length; i++) {
                double d = dz[i];
                gb[i] += d;
                if (d == 0.0) continue;   // common with ReLU; nothing to add
                double[] row = gw[i];
                for (int j = 0; j < row.length; j++) row[j] += d * layerInput[j];
            }

            if (l > 0) {
                // gradient w.r.t. the previous layer's activations: W^T * dz
                double[] prevGradA = gradA[l - 1];
                java.util.Arrays.fill(prevGradA, 0.0);
                for (int i = 0; i < dz.length; i++) {
                    double d = dz[i];
                    if (d == 0.0) continue;
                    double[] wi = w[i];
                    for (int j = 0; j < prevGradA.length; j++) prevGradA[j] += wi[j] * d;
                }
                DenseLayer prev = network.layer(l - 1);
                Activation act = prev.activation();
                act.backward(prev.preActivations(), prev.activations(), prevGradA, gradZ[l - 1]);
            }
        }
        return output;
    }
}
