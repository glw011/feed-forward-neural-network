package io.github.glw011.ffnn.engine.training;

public class LayerGrads {
    double[] error;
    double[][] weightGrads;
    double[] biasGrads;

    LayerGrads(int layerSize, int prevLayerSize) {
        this.error = new double[layerSize];
        this.weightGrads = new double[layerSize][prevLayerSize];
        this.biasGrads = new double[layerSize];
    }

    public double[] errors() {return this.error;}
    public double[][] weights() {return this.weightGrads;}
    public double[] bias() {return this.biasGrads;}

    public void clear() {
        for(int i=0; i < this.error.length; i++) {
            for(int j=0; j < this.weightGrads[i].length; j++) {
                this.weightGrads[i][j] = 0.f;
            }
            this.error[i] = 0.f;
            this.biasGrads[i] = 0.f;
        }
    }


}
