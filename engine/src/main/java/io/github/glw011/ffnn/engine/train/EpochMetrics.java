package io.github.glw011.ffnn.engine.train;

/**
 * What happened during one training epoch.
 *
 * @param epoch         1-based epoch number
 * @param trainLoss     mean loss over the epoch's samples (measured before each batch's update)
 * @param trainAccuracy fraction (0-1) of training samples classified correctly during the epoch
 * @param seconds       wall-clock duration of the epoch
 */
public record EpochMetrics(int epoch, double trainLoss, double trainAccuracy, double seconds) {}
