package io.github.glw011.ffnn.app.document;

/**
 * Which trial produced a set of weights.
 *
 * @param runId experiment run id
 * @param trial 1-based trial number
 */
public record WeightsOrigin(String runId, int trial) {}
