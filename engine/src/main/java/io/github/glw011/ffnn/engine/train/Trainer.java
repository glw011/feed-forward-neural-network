package io.github.glw011.ffnn.engine.train;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import io.github.glw011.ffnn.engine.core.CancellationToken;
import io.github.glw011.ffnn.engine.core.Rng;
import io.github.glw011.ffnn.engine.model.DenseLayer;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.Prediction;
import io.github.glw011.ffnn.engine.optim.Optimizer;
import io.github.glw011.ffnn.engine.optim.Optimizers;
import io.github.glw011.ffnn.engine.optim.Sgd;

/**
 * Mini-batch stochastic gradient descent. Each epoch shuffles the samples, splits them into batches
 * (the last batch may be smaller), averages each batch's gradients, and updates the weights once per
 * batch. Deterministic: the same network, samples, settings, and seed give bit-identical weights.
 */
public final class Trainer {
    private final String optimizerId;

    public Trainer() {
        this(Sgd.ID);
    }

    public Trainer(String optimizerId) {
        this.optimizerId = optimizerId;
    }

    /**
     * Trains {@code network} in place.
     *
     * @param seed controls the shuffle order (weight initialization is done separately by the caller)
     * @return metrics for each completed epoch
     * @throws io.github.glw011.ffnn.engine.core.CancelledException if {@code token} is cancelled (checked
     *         between batches); the network is left partly trained and the caller should restore it
     * @throws TrainingUnstableException if the loss or weights become NaN or infinite
     */
    public List<EpochMetrics> train(Network network, Samples samples, TrainingSettings settings, long seed,
                                    TrainingListener listener, CancellationToken token) {
        if (samples.inputSize() != network.structure().inputSize()
                || samples.classCount() != network.structure().outputSize()) {
            throw new IllegalArgumentException("Samples don't match network " + network.structure().describe());
        }
        RandomGenerator rng = Rng.create(seed);
        Optimizer optimizer = Optimizers.create(optimizerId);
        Backprop backprop = new Backprop(network);
        Gradients grads = new Gradients(network.structure());

        int n = samples.size();
        int batchSize = Math.min(settings.batchSize(), n);
        int batchCount = (n + batchSize - 1) / batchSize;
        double[] input = new double[samples.inputSize()];
        double[] target = new double[samples.classCount()];
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;

        List<EpochMetrics> history = new ArrayList<>(settings.epochs());
        for (int epoch = 1; epoch <= settings.epochs(); epoch++) {
            long start = System.nanoTime();
            shuffle(order, rng);
            double lossSum = 0.0;
            int correct = 0;

            for (int b = 0; b < batchCount; b++) {
                token.throwIfCancelled();
                int from = b * batchSize;
                int to = Math.min(from + batchSize, n);
                double batchLoss = 0.0;
                for (int k = from; k < to; k++) {
                    int idx = order[k];
                    int label = samples.label(idx);
                    samples.copyInput(idx, input);
                    target[label] = 1.0;
                    double[] output = backprop.accumulate(input, target, grads);
                    batchLoss += network.loss().value(output, target);
                    target[label] = 0.0;
                    if (Prediction.argmax(output) == label) correct++;
                }
                if (!Double.isFinite(batchLoss)) throw new TrainingUnstableException(epoch);
                lossSum += batchLoss;

                grads.scale(1.0 / (to - from));
                for (int l = 0; l < network.layerCount(); l++) {
                    DenseLayer layer = network.layer(l);
                    optimizer.update(l, layer.weights(), layer.biases(), grads.weights[l], grads.biases[l],
                            settings.learningRate());
                }
                grads.clear();
                listener.onBatch(epoch, b + 1, batchCount);
            }

            if (!parametersFinite(network)) throw new TrainingUnstableException(epoch);
            EpochMetrics metrics = new EpochMetrics(epoch, lossSum / n, (double) correct / n,
                    (System.nanoTime() - start) / 1e9);
            history.add(metrics);
            listener.onEpochEnd(metrics);
        }
        return history;
    }

    /** Fisher-Yates shuffle. */
    private static void shuffle(int[] a, RandomGenerator rng) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    private static boolean parametersFinite(Network network) {
        for (int l = 0; l < network.layerCount(); l++) {
            DenseLayer layer = network.layer(l);
            for (double[] row : layer.weights()) for (double v : row) if (!Double.isFinite(v)) return false;
            for (double v : layer.biases()) if (!Double.isFinite(v)) return false;
        }
        return true;
    }
}
