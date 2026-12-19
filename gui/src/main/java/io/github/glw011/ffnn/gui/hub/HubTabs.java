package io.github.glw011.ffnn.gui.hub;

import java.util.List;

/** The Network hub's tabs, in order. Adding a tab = one class + one line here. */
public final class HubTabs {
    private HubTabs() {}

    public static List<HubTab> create(HubContext hub) {
        return List.of(
                new TrainTab(hub),
                new TestTab(hub),
                new TryItTab(hub),
                new ResultsTab(hub),
                new WeightsTab(hub)
        );
    }
}
