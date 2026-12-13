package io.github.glw011.ffnn.engine.core;

/** Something that has a stable string id, used to save it in files and look it up in a {@link Registry}. */
public interface Identified {
    /** Stable, lowercase id (e.g. {@code "relu"}). Never change an id once files using it exist. */
    String id();
}
