package io.github.glw011.ffnn.app.persist;

import io.github.glw011.ffnn.data.DataSet;

public record DataSnapshot(DataSet trainingData, DataSet testingData) {}
