package io.github.glw011.ffnn.gui.datasets;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileFilter;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.app.data.DatasetLibrary;
import io.github.glw011.ffnn.app.document.NameValidator;
import io.github.glw011.ffnn.data.DatasetFormatException;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.data.ImageShape;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.ValidatedField;

/**
 * The import form (FR-93): choose the file(s), see what's in them, then give the dataset a name, a role and
 * (for pictures) a width × height. Problems with the files are shown in the form, in plain words. Reading and
 * copying run in the background through {@link Runner}, which tests replace with a synchronous one.
 */
public final class ImportDatasetPanel extends JPanel {
    static final int MAX_SIDE = 4096;

    /** Runs slow work off the UI thread and reports back on it. */
    @FunctionalInterface
    public interface Runner {
        <T> void run(Callable<T> work, Consumer<T> done, Consumer<Exception> failed);

        Runner SWING = new Runner() {
            @Override public <T> void run(Callable<T> work, Consumer<T> done, Consumer<Exception> failed) {
                new SwingWorker<T, Void>() {
                    @Override protected T doInBackground() throws Exception {
                        return work.call();
                    }

                    @Override protected void done() {
                        try {
                            done.accept(get());
                        } catch (java.util.concurrent.ExecutionException e) {
                            failed.accept(e.getCause() instanceof Exception ex ? ex : new Exception(e.getCause()));
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }.execute();
            }
        };
    }

    private final Messages m;
    private final DatasetLibrary library;
    private final Runner runner;
    private final JLabel files = new JLabel();
    private final JButton choose;
    private final JTextArea summary;
    private final JTextArea explain;
    private final ValidatedField name;
    private final JRadioButton training;
    private final JRadioButton test;
    private final JCheckBox pictures;
    private final JSpinner width = new JSpinner(new SpinnerNumberModel(28, 1, MAX_SIDE, 1));
    private final JSpinner height = new JSpinner(new SpinnerNumberModel(28, 1, MAX_SIDE, 1));
    private final JLabel shapeProblem = new JLabel(" ");
    private final JLabel status = new JLabel(" ");
    private final List<Runnable> changeListeners = new java.util.ArrayList<>();

    private DatasetLibrary.Prepared prepared;
    private boolean working;

    public ImportDatasetPanel(Messages m, DatasetLibrary library, DatasetRole role, Runner runner) {
        super(new GridBagLayout());
        this.m = m;
        this.library = library;
        this.runner = runner;

        choose = new JButton(m.get("import.choose"));
        choose.setToolTipText(m.get("import.choose.tip"));
        choose.addActionListener(e -> chooseFiles());
        summary = narrow(Ui.wrappingNote(m.get("import.none")));
        summary.setName("summary");
        name = new ValidatedField(24, s -> prepared == null ? Optional.empty() : library.nameProblem(s));
        name.field().setName("datasetName");
        training = new JRadioButton(m.get("import.role.training"), role == DatasetRole.TRAINING);
        test = new JRadioButton(m.get("import.role.test"), role == DatasetRole.TEST);
        training.setToolTipText(m.get("import.role.training.tip"));
        test.setToolTipText(m.get("import.role.test.tip"));
        ButtonGroup roles = new ButtonGroup();
        roles.add(training);
        roles.add(test);
        pictures = new JCheckBox(m.get("import.pictures"), true);
        pictures.setToolTipText(m.get("import.pictures.tip"));
        width.setName("width");
        height.setName("height");
        shapeProblem.putClientProperty(FlatClientProperties.STYLE, "foreground: $Component.error.focusedBorderColor");

        int row = 0;
        explain = narrow(Ui.wrappingNote(m.get("import.explain")));
        add(explain, wide(row++, 0));
        JPanel fileRow = new JPanel(new BorderLayout(Ui.GAP / 2, 0));
        fileRow.add(choose, BorderLayout.WEST);
        fileRow.add(files, BorderLayout.CENTER);
        add(fileRow, wide(row++, Ui.GAP / 2));
        add(summary, wide(row++, Ui.GAP / 2));

        row = field(row, m.get("import.name"), name);
        JPanel roleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Ui.GAP / 2, 0));
        roleRow.add(training);
        roleRow.add(test);
        row = field(row, m.get("import.role"), roleRow);
        JPanel shapeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        shapeRow.add(pictures);
        shapeRow.add(width);
        shapeRow.add(new JLabel("×"));
        shapeRow.add(height);
        shapeRow.add(new JLabel(m.get("import.pixels")));
        row = field(row, m.get("import.shape"), shapeRow);
        add(shapeProblem, wide(row++, 0));
        add(status, wide(row, Ui.GAP / 2));

        name.addChangeListener(this::changed);
        training.addActionListener(e -> changed());
        test.addActionListener(e -> changed());
        pictures.addActionListener(e -> changed());
        width.addChangeListener(e -> changed());
        height.addChangeListener(e -> changed());
        changed();
    }

    /**
     * A wrapping text area that doesn't ask for the width of its text on one line: GridBagLayout would
     * otherwise fall back to everyone's minimum size and clip it. It takes the width the other rows set.
     */
    private static JTextArea narrow(JTextArea area) {
        JTextArea a = new JTextArea(area.getText()) {
            @Override public java.awt.Dimension getPreferredSize() {
                java.awt.Dimension d = super.getPreferredSize();
                return new java.awt.Dimension(Math.min(d.width, 200), d.height);
            }
        };
        a.setColumns(0);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setEditable(false);
        a.setFocusable(false);
        a.setOpaque(false);
        a.setBorder(null);
        a.setFont(area.getFont());
        a.putClientProperty(FlatClientProperties.STYLE, area.getClientProperty(FlatClientProperties.STYLE));
        return a;
    }

    private static GridBagConstraints wide(int row, int top) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = row;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(top, 0, 0, 0);
        return c;
    }

    private int field(int row, String label, JComponent field) {
        GridBagConstraints l = new GridBagConstraints();
        l.gridx = 0;
        l.gridy = row;
        l.anchor = GridBagConstraints.WEST;
        l.insets = new Insets(Ui.GAP / 2, 0, 0, Ui.GAP);
        add(new JLabel(label), l);
        GridBagConstraints f = new GridBagConstraints();
        f.gridx = 1;
        f.gridy = row;
        f.fill = GridBagConstraints.HORIZONTAL;
        f.weightx = 1;
        f.anchor = GridBagConstraints.WEST;
        f.insets = new Insets(Ui.GAP / 2, 0, 0, 0);
        add(field, f);
        return row + 1;
    }

    /** Called whenever whether Import can be pressed may have changed. */
    public void addChangeListener(Runnable listener) {
        changeListeners.add(listener);
    }

    private void chooseFiles() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(m.get("import.choose.title"));
        chooser.setMultiSelectionEnabled(true);
        chooser.setFileFilter(new FileFilter() {
            @Override public boolean accept(File f) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                return f.isDirectory() || n.endsWith(".csv") || n.endsWith(".gz") || n.contains("idx") || n.contains("ubyte");
            }

            @Override public String getDescription() {
                return m.get("import.choose.filter");
            }
        });
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File[] chosen = chooser.getSelectedFiles();
        if (chosen.length == 0 && chooser.getSelectedFile() != null) chosen = new File[] {chooser.getSelectedFile()};
        read(java.util.Arrays.stream(chosen).map(File::toPath).toList());
    }

    /** Reads and checks the files in the background, then shows what's in them or what's wrong. */
    public void read(List<Path> paths) {
        prepared = null;
        working = true;
        files.setText(String.join(", ", paths.stream().map(p -> p.getFileName().toString()).toList()));
        summary.setText(m.get("import.reading"));
        status.setText(" ");
        changed();
        runner.run(() -> library.prepare(paths), this::showPrepared, this::showReadProblem);
    }

    private void showPrepared(DatasetLibrary.Prepared p) {
        working = false;
        prepared = p;
        summary.setText(m.get("import.found", Format.number(p.size()), Format.number(p.inputSize()), p.classCount() - 1,
                p.format().description()));
        if (name.text().isBlank()) name.setText(suggestName(p.files().get(0)));
        name.validateNow();
        Optional<ImageShape> shape = p.suggestedShape();
        pictures.setSelected(shape.isPresent());
        shape.ifPresent(s -> {
            width.setValue(s.width());
            height.setValue(s.height());
        });
        changed();
    }

    private void showReadProblem(Exception e) {
        working = false;
        prepared = null;
        String detail = e instanceof DatasetFormatException ? e.getMessage()
                : m.get("import.readFailed", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        summary.setText(m.get("import.problem") + "\n" + detail);
        changed();
    }

    /** A name from the file name, with characters names can't have replaced by spaces. */
    static String suggestName(Path file) {
        String base = file.getFileName().toString().replaceAll("(?i)(\\.gz)$", "").replaceAll("\\.[^.]*$", "");
        String clean = base.replaceAll("[^A-Za-z0-9 _-]+", " ").replaceAll(" +", " ").strip();
        if (clean.length() > NameValidator.MAX_LENGTH) clean = clean.substring(0, NameValidator.MAX_LENGTH).strip();
        return clean;
    }

    private void changed() {
        boolean ready = prepared != null;
        name.setEditable(ready && !working);
        training.setEnabled(ready && !working);
        test.setEnabled(ready && !working);
        pictures.setEnabled(ready && !working);
        width.setEnabled(ready && !working && pictures.isSelected());
        height.setEnabled(ready && !working && pictures.isSelected());
        choose.setEnabled(!working);
        Optional<String> sp = shapeProblem();
        shapeProblem.setText(sp.orElse(" "));
        changeListeners.forEach(Runnable::run);
    }

    private Optional<String> shapeProblem() {
        if (prepared == null || !pictures.isSelected()) return Optional.empty();
        int w = (Integer) width.getValue(), h = (Integer) height.getValue();
        if ((long) w * h == prepared.inputSize()) return Optional.empty();
        return Optional.of(m.get("import.shape.wrong", w, h, Format.number((long) w * h), Format.number(prepared.inputSize())));
    }

    /** Whether everything needed is filled in and fine. */
    public boolean canImport() {
        return prepared != null && !working && name.isValueValid() && shapeProblem().isEmpty();
    }

    /** Copies the files into the workspace in the background; {@code done} gets the new dataset. */
    public void importNow(Consumer<DatasetInfo> done) {
        if (!canImport()) return;
        DatasetLibrary.Prepared p = prepared;
        String datasetName = name.text().trim();
        DatasetRole role = training.isSelected() ? DatasetRole.TRAINING : DatasetRole.TEST;
        ImageShape shape = pictures.isSelected() ? new ImageShape((Integer) width.getValue(), (Integer) height.getValue()) : null;
        working = true;
        status.setText(m.get("import.copying"));
        changed();
        runner.run(() -> library.add(p, datasetName, role, shape), info -> {
            working = false;
            status.setText(" ");
            changed();
            done.accept(info);
        }, e -> {
            working = false;
            status.setText("<html>" + m.get("import.failed", e.getMessage()) + "</html>");
            changed();
        });
    }

    // For tests
    String summaryText() { return summary.getText(); }
    String shapeProblemText() { return shapeProblem.getText(); }
    String statusText() { return status.getText(); }
    ValidatedField nameField() { return name; }
    JRadioButton trainingButton() { return training; }
    JCheckBox picturesBox() { return pictures; }
    JSpinner widthSpinner() { return width; }
    JSpinner heightSpinner() { return height; }
}
