package io.github.glw011.ffnn.data;

/** What a dataset is used for. */
public enum DatasetRole {
    /** Practice examples the network learns from. */
    TRAINING,
    /** Examples kept aside to measure how well the network learned. */
    TEST
}
