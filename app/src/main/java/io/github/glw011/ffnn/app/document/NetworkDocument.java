package io.github.glw011.ffnn.app.document;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import io.github.glw011.ffnn.app.data.DatasetLibrary;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

/**
 * The "open network": its weights, name, training settings, status, and history, plus whether it
 * has unsaved changes. All changes go through this class so its rules (e.g. FR-48a) always hold and
 * listeners hear about every change. Not thread-safe: background work should operate on a copy of the
 * network and apply results here on one thread.
 */
public final class NetworkDocument {
    private String name;
    private final Network network;
    private TrainingSettings settings;
    private TrainingStatus status;
    private WeightsOrigin weightsOrigin;
    private final History history;
    private final String trainingDataset;
    private boolean dirty;
    private final EnumSet<UnsavedChange> unsaved = EnumSet.noneOf(UnsavedChange.class);
    private final List<Consumer<NetworkDocument>> listeners = new CopyOnWriteArrayList<>();

    /** Restores a document exactly as saved, for a network that learns from the bundled MNIST training set. */
    public NetworkDocument(String name, Network network, TrainingSettings settings, TrainingStatus status,
                           WeightsOrigin weightsOrigin, History history) {
        this(name, network, settings, status, weightsOrigin, history, DatasetLibrary.MNIST_TRAINING_ID);
    }

    /**
     * Restores a document exactly as saved.
     *
     * @param trainingDataset id of the dataset it learns from ({@link DatasetLibrary}); null means MNIST training
     */
    public NetworkDocument(String name, Network network, TrainingSettings settings, TrainingStatus status,
                           WeightsOrigin weightsOrigin, History history, String trainingDataset) {
        this.trainingDataset = trainingDataset != null ? trainingDataset : DatasetLibrary.MNIST_TRAINING_ID;
        this.name = NameValidator.requireValid(name);
        this.network = Objects.requireNonNull(network);
        this.settings = Objects.requireNonNull(settings);
        this.status = Objects.requireNonNull(status);
        this.weightsOrigin = weightsOrigin;
        this.history = Objects.requireNonNull(history);
    }

    /** A brand-new, untrained network with random weights from {@code seed}. Starts with unsaved changes. */
    public static NetworkDocument createNew(String name, NetworkStructure structure, TrainingSettings settings, long seed) {
        return createNew(name, structure, settings, seed, DatasetLibrary.MNIST_TRAINING_ID);
    }

    /** A brand-new, untrained network that learns from the dataset with id {@code trainingDataset}. */
    public static NetworkDocument createNew(String name, NetworkStructure structure, TrainingSettings settings, long seed,
                                            String trainingDataset) {
        SettingsLimits.requireValid(settings);
        NetworkDocument doc = new NetworkDocument(name, Network.create(structure, seed), settings,
                TrainingStatus.UNTRAINED, null, new History(), trainingDataset);
        doc.dirty = true;
        doc.unsaved.add(UnsavedChange.NEW);
        return doc;
    }

    public String name() { return name; }
    public Network network() { return network; }
    public NetworkStructure structure() { return network.structure(); }
    public TrainingSettings settings() { return settings; }
    public TrainingStatus status() { return status; }
    public History history() { return history; }
    public boolean isDirty() { return dirty; }

    /** What kinds of change aren't saved yet, so the app can name what "Don't save" would lose (UX-6). */
    public Set<UnsavedChange> unsavedChanges() { return unsaved.clone(); }

    /** Id of the dataset this network learns from ({@link DatasetLibrary}). Fixed when the network is made. */
    public String trainingDataset() { return trainingDataset; }

    /** The trial that produced the current weights, or null (untrained or imported). */
    public WeightsOrigin weightsOrigin() { return weightsOrigin; }

    /** Settings that actually produced the current weights (may differ from {@link #settings()} when NEEDS_RETRAINING). */
    /** The latest test of the weights the network has now, if they've been tested. */
    public java.util.Optional<TestRecord> currentScore() {
        if (!status.hasLearnedWeights()) return java.util.Optional.empty();
        java.util.Optional<TestRecord> latest = history.latestTestOf(weightsOrigin);
        if (weightsOrigin != null) return latest;
        // Imported weights have no trial: only a test taken since the latest import is theirs.
        java.util.Optional<java.time.Instant> since = history.latestImport().map(WeightsImport::importedAt);
        return latest.filter(t -> since.isEmpty() || !t.timestamp().isBefore(since.get()));
    }

    public TrainingSettings settingsOfCurrentWeights() {
        return history.run(weightsOrigin).map(TrainingRun::settings).orElse(null);
    }

    public void addListener(Consumer<NetworkDocument> l) { listeners.add(l); }
    public void removeListener(Consumer<NetworkDocument> l) { listeners.remove(l); }

    public void rename(String newName) {
        NameValidator.requireValid(newName);
        if (newName.equals(name)) return;
        name = newName;
        changed(UnsavedChange.RENAMED);
    }

    /**
     * Changes the training settings (FR-48/48a). If nothing differs, nothing happens. For an untrained
     * network the settings are simply applied; for a network with learned weights, the status becomes
     * NEEDS_RETRAINING. Weights and history are always kept.
     *
     * @return what changed (empty if nothing)
     * @throws IllegalArgumentException if the new settings are outside the user-facing limits
     */
    public SettingsChange updateTrainingSettings(TrainingSettings newSettings) {
        SettingsLimits.requireValid(newSettings);
        SettingsChange change = SettingsChange.between(settings, newSettings);
        if (change.isEmpty()) return change;
        settings = newSettings;
        if (status.hasLearnedWeights()) status = TrainingStatus.NEEDS_RETRAINING;
        changed(UnsavedChange.SETTINGS);
        return change;
    }

    /** Records a finished (or failed) training trial in the history. */
    public void recordTrainingRun(TrainingRun run) {
        history.add(run);
        changed(UnsavedChange.TRAINING);
    }

    /** Records a test in the history. */
    public void recordTest(TestRecord test) {
        history.add(test);
        changed(UnsavedChange.TESTS);
    }

    /** Replaces the weights with trained ones (e.g. the best trial's) and marks the network TRAINED. */
    public void applyTrainedWeights(Network trained, WeightsOrigin origin) {
        network.copyParametersFrom(trained);
        weightsOrigin = Objects.requireNonNull(origin);
        status = TrainingStatus.TRAINED;
        changed(UnsavedChange.WEIGHTS);
    }

    /**
     * Replaces the weights with imported ones, marks the network TRAINED_IMPORTED, and records the import in
     * the history (FR-92).
     *
     * @throws IllegalArgumentException if {@code imported} doesn't have exactly this network's shape
     */
    public void applyImportedWeights(Network imported, WeightsImport entry) {
        java.util.Objects.requireNonNull(entry);
        network.copyParametersFrom(imported);
        weightsOrigin = null;
        status = TrainingStatus.TRAINED_IMPORTED;
        history.add(entry);
        changed(UnsavedChange.WEIGHTS);
    }

    /** Everything needed to undo a training run that gets cancelled (FR-43). */
    public record Snapshot(Network weights, TrainingStatus status, WeightsOrigin origin) {}

    public Snapshot snapshot() {
        return new Snapshot(network.copy(), status, weightsOrigin);
    }

    /** Restores weights and status from {@code snapshot}. History is kept. */
    public void restore(Snapshot snapshot) {
        network.copyParametersFrom(snapshot.weights());
        status = snapshot.status();
        weightsOrigin = snapshot.origin();
        changed();
    }

    /** Called after the document is written to disk. */
    public void markSaved() {
        if (!dirty) return;
        dirty = false;
        unsaved.clear();
        fire();
    }

    private void changed() {
        dirty = true;
        fire();
    }

    private void changed(UnsavedChange kind) {
        unsaved.add(kind);
        changed();
    }

    private void fire() {
        for (Consumer<NetworkDocument> l : listeners) l.accept(this);
    }
}
