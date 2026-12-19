package io.github.glw011.ffnn.app.data;

import java.time.Instant;
import java.util.Objects;

import io.github.glw011.ffnn.data.DatasetMeta;
import io.github.glw011.ffnn.data.DatasetRole;

/**
 * A dataset the student can pick, known without loading its samples.
 *
 * @param id         stable id: the folder name in {@code workspace/datasets/}, or a fixed id for bundled data
 * @param meta       name, role, sizes, image shape, and source
 * @param bundled    true for the data that ships with the app (it can't be removed)
 * @param importedAt when it was imported, or null for bundled data
 */
public record DatasetInfo(String id, DatasetMeta meta, boolean bundled, Instant importedAt) {

    public DatasetInfo {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(meta, "meta");
    }

    public String name() { return meta.name(); }
    public DatasetRole role() { return meta.role(); }
}
