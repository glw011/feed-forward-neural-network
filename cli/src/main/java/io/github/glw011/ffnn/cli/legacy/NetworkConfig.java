package io.github.glw011.ffnn.cli.legacy;

/** Sizes and training settings typed into the CLI's "custom network" menu. */
public record NetworkConfig(int inputSize, int outputSize, int[] hiddenSizes, int batchSize, int epochs, double learningRate) {}
