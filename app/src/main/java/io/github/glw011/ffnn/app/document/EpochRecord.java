package io.github.glw011.ffnn.app.document;

/**
 * Metrics recorded after one training epoch (FR-47).
 *
 * @param epoch         1-based epoch number
 * @param trainLoss     mean training loss
 * @param trainAccuracy fraction (0-1) of training samples classified correctly
 * @param testAccuracy  fraction (0-1) of test samples classified correctly after the epoch, or null if not measured
 * @param seconds       duration of the epoch
 */
public record EpochRecord(int epoch, double trainLoss, double trainAccuracy, Double testAccuracy, double seconds) {}
