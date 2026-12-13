package io.github.glw011.ffnn.engine.config;

public class TestingConfig {
    boolean debug;               // prints additional network info for debugging
    boolean showDistributions;   // show distribution of output activations

    //int outputSize;              // number of nodes in output layer

    public TestingConfig() {
        this.debug = false;
        this.showDistributions = false;
    }

    public static TestingConfig defaultConfig() {
        return new TestingConfig();
    }

    public void debugOn() {this.debug = true;}
    public void debugOff() {this.debug = false;}

    public boolean debug() {return this.debug;}

    public void distributionsOn() {this.showDistributions = true;}
    public void distributionsOff() {this.showDistributions = false;}
}
