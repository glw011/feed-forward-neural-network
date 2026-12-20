package io.github.glw011.ffnn.gui.datasets;

import io.github.glw011.ffnn.app.data.Compatibility;
import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;

/** How datasets and their fit are worded in pickers. */
public final class DatasetText {
    private DatasetText() {}

    /**
     * The name to show in a picker. Bundled sets have their own wording ({@code <prefix>.<id>}, e.g.
     * {@code dataset.mnist-training}); imported ones show their name and size.
     */
    public static String label(Messages m, String prefix, DatasetInfo d) {
        String key = prefix + "." + d.id();
        String size = Format.number(d.meta().size());
        return m.has(key) ? m.get(key, size) : m.get(prefix + ".custom", d.name(), size);
    }

    /** Why a dataset doesn't fit, in plain words, or "" if it does. */
    public static String reason(Messages m, Compatibility fit) {
        return switch (fit.problem()) {
            case NONE -> "";
            case INPUT_SIZE -> m.get("dataset.noFit.inputs", Format.number(fit.datasetValue()), Format.number(fit.networkValue()));
            case TOO_MANY_CLASSES -> m.get("dataset.noFit.classes", fit.datasetValue(), fit.networkValue());
        };
    }
}
