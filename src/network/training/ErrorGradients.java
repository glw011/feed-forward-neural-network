package src.network.training;

import src.network.config.NetworkConfig;

public class ErrorGradients {
    LayerErrGrads[] hidLayer;
    LayerErrGrads outLayer;

    public ErrorGradients(NetworkConfig network) {
        this.hidLayer = new LayerErrGrads[network.hiddenLayerSizes().length];
        int prevLayerSize = network.inputSize();

        for(int i=0; i < network.hiddenLayerSizes().length; i++) {
            this.hidLayer[i] = new LayerErrGrads(network.hiddenLayerSizes()[i], prevLayerSize);
            prevLayerSize = network.hiddenLayerSizes()[i];
        }

        this.outLayer = new LayerErrGrads(network.outputSize(), prevLayerSize);
    }

    public LayerErrGrads toOutputLayer() {return this.outLayer;}

    public LayerErrGrads[] toHiddenLayer() {return this.hidLayer;}

    public void clear() {
        for(int i=0; i < hidLayer.length; i++) this.hidLayer[i].clear();
        outLayer.clear();
    }
}
