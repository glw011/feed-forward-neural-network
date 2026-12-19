package io.github.glw011.ffnn.gui.hub;

import java.awt.Component;
import java.io.IOException;
import java.util.Optional;

import io.github.glw011.ffnn.app.document.NameValidator;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.widgets.NameDialog;

/** "Save a copy first": keeps the network as it is now under a new name before something replaces its weights. */
final class NetworkCopies {
    private NetworkCopies() {}

    /**
     * Asks for a name and saves a copy of {@code doc}; the open network stays the one that changes.
     *
     * @return the copy's name, or empty if the student cancelled or saving failed (they have been told)
     */
    static Optional<String> saveCopy(Component parent, AppContext ctx, NetworkDocument doc) {
        Messages m = ctx.messages();
        Optional<String> name = NameDialog.ask(parent, m, m.get("hub.saveAs.title"), m.get("train.copy.prompt"),
                m.get("hub.saveAs.default", doc.name()), s -> NameValidator.problem(s)
                        .or(() -> ctx.networks().findExisting(s.trim()).map(x -> m.get("hub.nameTaken", x))));
        if (name.isEmpty()) return Optional.empty();
        NetworkDocument copy = new NetworkDocument(name.get(), doc.network().copy(), doc.settings(), doc.status(),
                doc.weightsOrigin(), doc.history().copy(), doc.trainingDataset());
        try {
            ctx.networks().save(copy);
            return Optional.of(copy.name());
        } catch (IOException e) {
            ctx.errors().show(parent, m.get("save.failed", copy.name()), m.get("save.failed.todo"), e);
            return Optional.empty();
        }
    }
}
