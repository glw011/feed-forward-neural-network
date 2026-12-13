package io.github.glw011.ffnn.app.persist;

import io.github.glw011.ffnn.engine.components.Layer;

public record LayersSnapshot(Layer[] hiddenLayers, Layer outputLayer) {}
