package io.github.glw011.ffnn.engine.util;


public class NNMath {
    // Performs dot product on 2 arrays of equal size and returns resulting scalar
    public static double vDot(double[] a, double[] b) {
        assert a.length == b.length : "Incompatible vector sizes for dot product";
        double result = 0.0f;
        for(int i=0; i<a.length; i++) result += a[i]*b[i];
        return result;
    }

    // Performs vector component addition for 2 arrays of equal size and return resulting vector
    public static double[] vAdd(double[] a, double[] b) {
        assert a.length == b.length : "Incompatible vector sizes for addition";
        double[] result = new double[a.length];
        for(int i=0; i<a.length; i++) result[i] = a[i]+b[i];
        return result;
    }

    public static double[] sigmoid(double[] logits) {
        double[] a = new double[logits.length];
        for(int i=0; i<logits.length; i++)
            a[i] = 1.f / (1.f + (double) Math.exp(-logits[i]));

        return a;
    }

    public static double[] reLU(double[] logits) {
        double[] a = new double[logits.length];
        for(int i=0; i<logits.length; i++)
            a[i] = Math.max(0, logits[i]);

        return a;
    }

    public static double[] softmax(double[] logits) {
        double[] d = new double[logits.length];
        double wtdSum = 0.f;
        
        // find max val to stabilize probability
        double zMax = logits[0];
        for(int i=0; i < logits.length; i++)
            if(logits[i] > zMax) zMax = logits[i];

        for(int i=0; i < logits.length; i++) {
            d[i] = Math.exp(logits[i] - zMax);
            wtdSum += d[i];
        }
        
        for(int i=0; i < logits.length; i++) d[i] /= wtdSum;
        
        return d;
    }
}