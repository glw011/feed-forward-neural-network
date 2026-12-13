package io.github.glw011.ffnn.gui.hub;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.AbstractButton;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.gui.AppContext;

/** What hub tabs share: the app services, the open network, and the "busy" state. */
public final class HubContext {
    private final AppContext app;
    private final Map<AbstractButton, String> needsTrained = new IdentityHashMap<>(); // button → its own tooltip
    private final List<AbstractButton> changesNetwork = new ArrayList<>();
    private final List<Consumer<Boolean>> busyListeners = new ArrayList<>();
    private boolean busy;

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
