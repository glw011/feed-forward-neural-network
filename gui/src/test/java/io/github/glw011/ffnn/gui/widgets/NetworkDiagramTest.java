package io.github.glw011.ffnn.gui.widgets;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class NetworkDiagramTest {
    @Test
    void describesAndPaintsAnyDepth() {
        NetworkDiagram d = new NetworkDiagram();
        d.setLayers(784, List.of(64, 64, 64), 10);
        assertThat(d.describe()).isEqualTo("784 → 64 → 64 → 64 → 10");
        d.setLayers(784, List.of(), 10);
        assertThat(d.describe()).isEqualTo("784 → 10");
        for (List<Integer> hidden : List.of(List.<Integer>of(), List.of(1024), Collections.nCopies(20, 1024))) {
            d.setLayers(784, hidden, 10);
            d.setSize(300, 200);
            BufferedImage img = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
            var g = img.createGraphics();
            d.paint(g);
            g.dispose();
        }
    }
}
