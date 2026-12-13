package io.github.glw011.ffnn.engine.training;

import io.github.glw011.ffnn.engine.config.NetworkConfig;

public class Gradients {
    LayerGrads[] hidLayer;
    LayerGrads outLayer;

    public Gradients(NetworkConfig network) {
        this.hidLayer = new LayerGrads[network.hiddenLayerSizes().length];
        int prevLayerSize = network.inputSize();

        for(int i=0; i < network.hiddenLayerSizes().length; i++) {
            this.hidLayer[i] = new LayerGrads(network.hiddenLayerSizes()[i], prevLayerSize);
            prevLayerSize = network.hiddenLayerSizes()[i];
        }

        this.outLayer = new LayerGrads(network.outputSize(), prevLayerSize);
    }

    public LayerGrads toOutLayer() {return this.outLayer;}

    public LayerGrads[] toHidLayer() {return this.hidLayer;}

    public void clear() {
        for(int i=0; i < hidLayer.length; i++) this.hidLayer[i].clear();
        outLayer.clear();
    }
}
