package io.github.glw011.ffnn.gui.hub;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Timer;

import com.formdev.flatlaf.FlatClientProperties;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.inference.InferenceService;
import io.github.glw011.ffnn.app.inference.MnistPreprocessor;
import io.github.glw011.ffnn.engine.model.Prediction;
import io.github.glw011.ffnn.gui.support.Format;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.Ui;
import io.github.glw011.ffnn.gui.widgets.AccuracyBars;
import io.github.glw011.ffnn.gui.widgets.DrawingCanvas;
import io.github.glw011.ffnn.gui.widgets.ScrollablePanel;

/** Draw a digit and watch the network guess it, live (FR-80 to FR-82). */
public final class TryItTab implements HubTab {
    private static final int PREVIEW_SCALE = 4;

    private final Messages m;
    private final JPanel panel = new ScrollablePanel(new GridBagLayout());
    private final DrawingCanvas canvas = new DrawingCanvas();
    private final JLabel guess = new JLabel(" ");
    private final JLabel sure = new JLabel(" ");
    private final JLabel notice = new JLabel(" ");
    private final AccuracyBars bars = new AccuracyBars();
    private final JLabel preview = new JLabel();
    private final Timer update;
    private InferenceService service;
    private JScrollPane scroll;

    public TryItTab(HubContext hub) {
        this.m = hub.app().messages();
        panel.setBorder(Ui.padding(Ui.GAP));
        // Coalesce mouse moves: at most one guess every 40 ms while drawing.
        update = new Timer(40, e -> refreshGuess());
        update.setRepeats(false);
        canvas.addChangeListener(update::restart);
        canvas.setToolTipText(m.get("try.canvas.tip"));

        JButton clear = new JButton(m.get("try.clear"));
        clear.setMnemonic(KeyEvent.VK_C);
        clear.setToolTipText(m.get("try.clear.tip"));
        clear.addActionListener(e -> {
            canvas.clear();
            refreshGuess();
        });

        JPanel left = new JPanel(new BorderLayout(0, 8));
        left.add(canvas, BorderLayout.CENTER);
        JPanel leftButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        leftButtons.add(clear);
        left.add(leftButtons, BorderLayout.SOUTH);

        guess.putClientProperty(FlatClientProperties.STYLE, "font: +16 bold");
        sure.putClientProperty(FlatClientProperties.STYLE_CLASS, "h3");
        notice.putClientProperty(FlatClientProperties.STYLE, "foreground: $Label.disabledForeground");
        bars.setPreferredSize(new Dimension(520, 190));
        int side = MnistPreprocessor.SIZE * PREVIEW_SCALE;
        preview.setPreferredSize(new Dimension(side + 2, side + 2));
        preview.setBorder(BorderFactory.createLineBorder(javax.swing.UIManager.getColor("Component.borderColor")));
        preview.setToolTipText(m.get("try.preview.tip"));

        JPanel answer = new JPanel(new GridBagLayout());
        GridBagConstraints a = new GridBagConstraints();
        a.gridx = 0;
        a.anchor = GridBagConstraints.NORTHWEST;
        a.insets = new Insets(0, 0, 6, 0);
        answer.add(guess, a);
        answer.add(sure, a);
        a.weightx = 1;
        a.fill = GridBagConstraints.HORIZONTAL;
        answer.add(notice, a);

        JPanel seen = new JPanel(new BorderLayout(0, 4));
        seen.add(new JLabel(m.get("try.preview")), BorderLayout.NORTH);
        seen.add(preview, BorderLayout.WEST);

        JPanel right = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        right.add(answer, c);
        c.gridx = 1;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(0, Ui.GAP, 0, 0);
        right.add(seen, c);
        c.gridx = 0;
        c.gridy = 1;
        c.gridwidth = 2;
        c.insets = new Insets(Ui.GAP, 0, 6, 0);
        right.add(Ui.subheading(m.get("try.bars")), c);
        c.gridy = 2;
        c.insets = new Insets(0, 0, 6, 0);
        right.add(bars, c);
        c.gridy = 3;
        c.weighty = 1;
        right.add(new JLabel(), c);

        GridBagConstraints p = new GridBagConstraints();
        p.gridx = 0;
        p.gridy = 0;
        p.gridwidth = 2;
        p.fill = GridBagConstraints.HORIZONTAL;
        p.weightx = 1;
        p.insets = new Insets(0, 0, Ui.GAP, 0);
        panel.add(Ui.wrappingNote(m.get("try.explain")), p);
        p.gridy = 1;
        p.gridwidth = 1;
        p.weightx = 0;
        p.weighty = 1;
        p.fill = GridBagConstraints.NONE;
        p.anchor = GridBagConstraints.NORTHWEST;
        p.insets = new Insets(0, 0, 0, Ui.GAP * 2);
        panel.add(left, p);
        p.gridx = 1;
        p.weightx = 1;
        p.insets = new Insets(0, 0, 0, 0);
        panel.add(right, p);
        refreshGuess();
    }

    @Override public String title() { return m.get("try.tab"); }

    @Override public JComponent component() {
        if (scroll == null) {
            scroll = new JScrollPane(panel);
            scroll.setBorder(BorderFactory.createEmptyBorder());
        }
        return scroll;
    }

    @Override public void documentChanged(NetworkDocument doc) {
        service = null;
        String problem = null;
        if (!doc.status().hasLearnedWeights()) {
            problem = m.get("try.untrained");
        } else if (doc.structure().inputSize() != MnistPreprocessor.SIZE * MnistPreprocessor.SIZE) {
            problem = m.get("try.notDigits");
        } else {
            service = new InferenceService(doc.network());
        }
        canvas.setEnabled(service != null);
        notice.setText(problem == null ? " " : "<html>" + problem + "</html>");
        refreshGuess();
    }

    void refreshGuess() {
        if (service == null) {
            show(null, new double[MnistPreprocessor.SIZE * MnistPreprocessor.SIZE]);
            guess.setText(m.get("try.waiting"));
            return;
        }
        InferenceService.Guess g = service.guess(canvas.ink(), DrawingCanvas.RESOLUTION, DrawingCanvas.RESOLUTION);
        show(g.prediction(), g.input());
    }

    private void show(Prediction p, double[] input) {
        if (p == null) {
            guess.setText(m.get("try.draw"));
            sure.setText(" ");
            bars.setValues(new double[0], new String[0]);
        } else {
            guess.setText(m.get("try.guess", p.label()));
            sure.setText(m.get("try.sure", Format.percent(p.confidence())));
            String[] labels = new String[p.probabilities().length];
            for (int d = 0; d < labels.length; d++) labels[d] = String.valueOf(d);
            bars.setValues(p.probabilities(), labels);
        }
        preview.setIcon(new ImageIcon(previewImage(input)));
    }

    /** The 28×28 picture the network sees, scaled up, ink on paper. */
    static BufferedImage previewImage(double[] input) {
        int n = MnistPreprocessor.SIZE;
        BufferedImage img = new BufferedImage(n * PREVIEW_SCALE, n * PREVIEW_SCALE, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int g = 255 - (int) Math.round(Math.max(0, Math.min(1, input[y * n + x])) * 255);
                int rgb = (g << 16) | (g << 8) | g;
                for (int dy = 0; dy < PREVIEW_SCALE; dy++) {
                    for (int dx = 0; dx < PREVIEW_SCALE; dx++) img.setRGB(x * PREVIEW_SCALE + dx, y * PREVIEW_SCALE + dy, rgb);
                }
            }
        }
        return img;
    }

    /** For tests. */
    DrawingCanvas canvas() { return canvas; }

    String guessText() { return guess.getText(); }
}
