package io.github.glw011.ffnn.gui.datasets;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.app.data.DatasetLibrary;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.data.ImageShape;
import io.github.glw011.ffnn.gui.support.Messages;

class ImportDatasetPanelTest {
    /** Runs the work right away, on the calling thread. */
    static final ImportDatasetPanel.Runner NOW = new ImportDatasetPanel.Runner() {
        @Override public <T> void run(Callable<T> work, Consumer<T> done, Consumer<Exception> failed) {
            T result;
            try {
                result = work.call();
            } catch (Exception e) {
                failed.accept(e);
                return;
            }
            done.accept(result);
        }
    };

    @TempDir Path dir;

    private interface UiTest {
        void run() throws Exception;
    }

    private static void onEdt(UiTest test) throws Exception {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                test.run();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    private DatasetLibrary library() throws IOException {
        return new DatasetLibrary(new Workspace(dir.resolve("ws")).ensureCreated());
    }

    private Path squares() throws IOException {
        return Files.writeString(dir.resolve("my_squares (v2).csv"), "0,0,255,0,0\n1,10,20,30,40\n2,1,2,3,4\n");
    }

    @Test
    void readsFilesThenImportsWithTheChosenNameRoleAndSize() throws Exception {
        DatasetLibrary library = library();
        Path csv = squares();
        onEdt(() -> {
            ImportDatasetPanel panel = new ImportDatasetPanel(Messages.load(AppConfig.get()), library, DatasetRole.TEST, NOW);
            assertThat(panel.canImport()).isFalse();
            assertThat(panel.nameField().field().isEditable()).isFalse();

            panel.read(List.of(csv));
            assertThat(panel.summaryText()).contains("Found 3 examples").contains("4 numbers").contains("0 to 2");
            assertThat(panel.nameField().text()).isEqualTo("my_squares v2");
            assertThat(panel.picturesBox().isSelected()).isTrue();
            assertThat(panel.widthSpinner().getValue()).isEqualTo(2);
            assertThat(panel.heightSpinner().getValue()).isEqualTo(2);
            assertThat(panel.canImport()).isTrue();

            panel.widthSpinner().setValue(3);
            assertThat(panel.shapeProblemText()).contains("3 × 2 is 6 pixels").contains("4 numbers");
            assertThat(panel.canImport()).isFalse();
            panel.picturesBox().doClick();   // not pictures: no size needed
            assertThat(panel.shapeProblemText()).isBlank();
            assertThat(panel.canImport()).isTrue();
            panel.picturesBox().doClick();
            panel.widthSpinner().setValue(1);
            panel.heightSpinner().setValue(4);

            panel.nameField().setText("Squares");
            panel.trainingButton().doClick();
            DatasetInfo[] imported = new DatasetInfo[1];
            panel.importNow(info -> imported[0] = info);
            assertThat(imported[0]).isNotNull();
            assertThat(imported[0].name()).isEqualTo("Squares");
            assertThat(imported[0].role()).isEqualTo(DatasetRole.TRAINING);
            assertThat(imported[0].meta().image()).contains(new ImageShape(1, 4));
        });
        assertThat(library.list(DatasetRole.TRAINING)).extracting(DatasetInfo::name).contains("Squares");
    }

    @Test
    void explainsWhatIsWrongWithTheFiles() throws Exception {
        DatasetLibrary library = library();
        Path bad = Files.writeString(dir.resolve("bad.csv"), "0,1,2\n1,1\n");
        onEdt(() -> {
            ImportDatasetPanel panel = new ImportDatasetPanel(Messages.load(AppConfig.get()), library, DatasetRole.TEST, NOW);
            panel.read(List.of(bad));
            assertThat(panel.summaryText()).startsWith("These files can't be imported:").contains("line 2");
            assertThat(panel.canImport()).isFalse();
        });
    }

    @Test
    void namesAlreadyInUseCantBeImported() throws Exception {
        DatasetLibrary library = library();
        Path csv = squares();
        onEdt(() -> {
            ImportDatasetPanel panel = new ImportDatasetPanel(Messages.load(AppConfig.get()), library, DatasetRole.TEST, NOW);
            panel.read(List.of(csv));
            panel.nameField().setText("MNIST test");
            assertThat(panel.nameField().message()).contains("already a dataset");
            assertThat(panel.canImport()).isFalse();
        });
    }

    @Test
    void suggestedNamesOnlyUseAllowedCharacters() {
        assertThat(ImportDatasetPanel.suggestName(Path.of("emnist-letters-train.csv"))).isEqualTo("emnist-letters-train");
        assertThat(ImportDatasetPanel.suggestName(Path.of("train-images-idx3-ubyte.gz"))).isEqualTo("train-images-idx3-ubyte");
        assertThat(ImportDatasetPanel.suggestName(Path.of("a.b.c.csv"))).isEqualTo("a b c");
        assertThat(ImportDatasetPanel.suggestName(Path.of("x".repeat(60) + ".csv"))).hasSize(40);
    }
}
