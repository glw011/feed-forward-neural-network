package io.github.glw011.ffnn.gui.hub;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.AbstractButton;

import io.github.glw011.ffnn.app.data.Compatibility;
import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.gui.AppContext;

/**
 * What hub tabs share: the app services, the open network, the "busy" state, and the test dataset chosen on
 * the Test tab (training trials are tested on it too, FR-41).
 */
public final class HubContext {
    private final AppContext app;
    private final Map<AbstractButton, String> needsTrained = new IdentityHashMap<>(); // button → its own tooltip
    private final List<AbstractButton> changesNetwork = new ArrayList<>();
    private final List<Consumer<Boolean>> busyListeners = new ArrayList<>();
    private final List<Runnable> testDatasetListeners = new ArrayList<>();
    private boolean busy;
    private String chosenTestDataset;

    private HubContext(AppContext app) {
        this.app = app;
    }

    public static HubContext create(AppContext app) {
        return new HubContext(app);
    }

    public AppContext app() {
        return app;
    }

    /** The open network (null only before one is opened). */
    public NetworkDocument doc() {
        return app.session().current();
    }

    /**
     * Long work on this network is running (training, testing). While busy, the student can't leave
     * the hub, and actions that change the network are disabled (FR-42).
     */
    public void setBusy(boolean busy) {
        if (this.busy == busy) return;
        this.busy = busy;
        refreshActions();
        busyListeners.forEach(l -> l.accept(busy));
    }

    public boolean isBusy() {
        return busy;
    }

    public void onBusyChanged(Consumer<Boolean> listener) {
        busyListeners.add(listener);
    }

    /** A test dataset and whether it fits the open network. */
    public record TestChoice(DatasetInfo dataset, Compatibility fit) {}

    /** Every test dataset, bundled first, with whether it fits the open network. */
    public List<TestChoice> testChoices() {
        NetworkDocument doc = doc();
        return app.datasets().list(DatasetRole.TEST).stream()
                .map(d -> new TestChoice(d, doc == null ? Compatibility.OK : Compatibility.check(d, doc.structure())))
                .toList();
    }

    /**
     * The test dataset to use: the one last chosen if it still fits the open network, otherwise the first that
     * fits (MNIST test for MNIST networks), or null if none does.
     */
    public DatasetInfo testDataset() {
        List<TestChoice> choices = testChoices();
        for (TestChoice c : choices) if (c.fit().ok() && c.dataset().id().equals(chosenTestDataset)) return c.dataset();
        for (TestChoice c : choices) if (c.fit().ok()) return c.dataset();
        return null;
    }

    public void chooseTestDataset(DatasetInfo dataset) {
        String id = dataset == null ? null : dataset.id();
        if (java.util.Objects.equals(id, chosenTestDataset)) return;
        chosenTestDataset = id;
        testDatasetListeners.forEach(Runnable::run);
    }

    /** Called when the chosen test dataset changes, or a dataset was imported. */
    public void onTestDatasetChanged(Runnable listener) {
        testDatasetListeners.add(listener);
    }

    /** Tells the tabs that the list of datasets changed (after an import). */
    public void datasetsChanged() {
        testDatasetListeners.forEach(Runnable::run);
    }

    /** The open network's training dataset, or empty if it is no longer in the workspace. */
    public java.util.Optional<DatasetInfo> trainingDataset() {
        NetworkDocument doc = doc();
        return doc == null ? java.util.Optional.empty() : app.datasets().find(doc.trainingDataset());
    }

    /** Enabled only when the network has learned weights and nothing is running. */
    public <T extends AbstractButton> T requireTrained(T action) {
        needsTrained.put(action, action.getToolTipText());
        refreshActions();
        return action;
    }

    /** Disabled while something is running. */
    public <T extends AbstractButton> T changesNetwork(T action) {
        changesNetwork.add(action);
        refreshActions();
        return action;
    }

    /** Re-checks which actions are enabled (after the network or its status changes). */
    public void refresh() {
        refreshActions();
    }

    private void refreshActions() {
        NetworkDocument doc = doc();
        boolean trained = doc != null && doc.status().hasLearnedWeights();
        String tip = app.messages().get("hub.trainFirst");
        needsTrained.forEach((b, ownTip) -> {
            b.setEnabled(trained && !busy);
            b.setToolTipText(trained ? ownTip : tip);
        });
        for (AbstractButton b : changesNetwork) b.setEnabled(!busy);
    }
}
