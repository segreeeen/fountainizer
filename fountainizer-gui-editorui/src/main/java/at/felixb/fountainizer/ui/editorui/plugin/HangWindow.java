package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.common.TextResources;

import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import at.felixb.fountainizer.ui.editorui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.Duration;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The window that says a plugin keeps the editor from answering, and why only a restart helps. The JavaFX thread
 * hangs then, so it is a window of AWT/Swing, with a thread of its own. It offers to start again without the plugin
 * or to wait; when the plugin lets go of the JavaFX thread, the window closes by itself.
 */
final class HangWindow implements FxWatchdog.Listener {

    private static final System.Logger LOG = System.getLogger(HangWindow.class.getName());
    /** The width of the texts, in pixels of Swing. */
    private static final int TEXT_WIDTH = 460;
    /** At most this many calls of the stack are shown in the details. */
    private static final int MAX_FRAMES = 60;

    private final Consumer<HangCulprit> restart;
    private final Runnable waiting;
    private final BiConsumer<HangCulprit, Duration> freed;
    /** Used on the thread of Swing only. */
    private JDialog dialog;
    private boolean restarting;

    /**
     * @param restart starts the editor again without the plugins of a culprit; called on a thread of its own
     * @param waiting the user wants to wait; the window comes again if the plugin does not let go
     * @param freed   the plugin let go of the JavaFX thread after it had been named
     */
    HangWindow(Consumer<HangCulprit> restart, Runnable waiting, BiConsumer<HangCulprit, Duration> freed) {
        this.restart = restart;
        this.waiting = waiting;
        this.freed = freed;
    }

    @Override
    public void hung(HangCulprit culprit, Duration busy) {
        LOG.log(System.Logger.Level.WARNING, "The JavaFX thread hangs in " + culprit.plugins().keySet() + " for "
                + busy.toSeconds() + " s");
        try {
            SwingUtilities.invokeLater(() -> show(culprit, busy));
        } catch (RuntimeException | Error e) { // no window system for Swing: the log says it
            LOG.log(System.Logger.Level.ERROR, "The window about the hanging plugin cannot be shown", e);
        }
    }

    @Override
    public void freed(HangCulprit culprit, Duration busy) {
        SwingUtilities.invokeLater(() -> {
            if (restarting) {
                return;
            }
            if (dialog != null) {
                dialog.dispose();
                dialog = null;
            }
            freed.accept(culprit, busy);
        });
    }

    private void show(HangCulprit culprit, Duration busy) {
        if (dialog != null || restarting) {
            return; // already shown
        }
        useOwnLook();
        dialog = new JDialog((java.awt.Frame) null, Messages.get(MessageKey.HANG_TITLE), false);
        dialog.setAlwaysOnTop(true);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
        JLabel heading = new JLabel(Messages.get(MessageKey.HANG_TITLE));
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() * 1.25f));
        texts.add(left(heading));
        texts.add(Box.createVerticalStrut(10));
        texts.add(left(paragraph(message(culprit, busy))));
        texts.add(Box.createVerticalStrut(10));
        texts.add(left(paragraph(why(culprit))));
        texts.add(Box.createVerticalStrut(10));
        texts.add(left(paragraph(Messages.get(MessageKey.HANG_SYSTEM))));
        texts.add(Box.createVerticalStrut(10));

        JTextArea frames = new JTextArea(details(culprit), 12, 60);
        frames.setEditable(false);
        frames.setFont(new Font(Font.MONOSPACED, Font.PLAIN, frames.getFont().getSize()));
        JScrollPane details = new JScrollPane(frames);
        details.setVisible(false);
        details.setPreferredSize(new Dimension(TEXT_WIDTH, 200));
        JButton showDetails = new JButton("▸ " + Messages.get(MessageKey.HANG_DETAILS));
        showDetails.setBorderPainted(false);
        showDetails.setContentAreaFilled(false);
        showDetails.addActionListener(event -> {
            details.setVisible(!details.isVisible());
            showDetails.setText((details.isVisible() ? "▾ " : "▸ ") + Messages.get(MessageKey.HANG_DETAILS));
            dialog.pack();
        });
        texts.add(left(showDetails));
        texts.add(left(details));

        JButton restartButton = new JButton(culprit.isCertain()
                ? Messages.get(MessageKey.HANG_RESTART_ONE, culprit.plugins().values().iterator().next())
                : Messages.get(MessageKey.HANG_RESTART_SEVERAL));
        JButton waitButton = new JButton(Messages.get(MessageKey.HANG_WAIT));
        JLabel state = new JLabel(" ");
        restartButton.addActionListener(event -> {
            restarting = true;
            restartButton.setEnabled(false);
            waitButton.setEnabled(false);
            state.setText(Messages.get(MessageKey.HANG_RESTARTING));
            Thread work = new Thread(() -> restart.accept(culprit), "fountainizer-restart");
            work.setDaemon(false);
            work.start();
        });
        waitButton.addActionListener(event -> waitNow());
        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                if (!restarting) {
                    waitNow();
                }
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 12, 12, 12));
        buttons.add(state);
        buttons.add(waitButton);
        buttons.add(restartButton);

        dialog.getContentPane().add(texts, BorderLayout.CENTER);
        dialog.getContentPane().add(buttons, BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(restartButton);
        dialog.pack();
        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);
        restartButton.requestFocusInWindow();
    }

    private void waitNow() {
        if (dialog != null) {
            dialog.dispose();
            dialog = null;
        }
        waiting.run();
    }

    private static JLabel paragraph(String text) {
        String html = TextResources.escapeHtml(text);
        return new JLabel("<html><div style=\"width:" + TEXT_WIDTH + "px\">" + html + "</div></html>");
    }

    private static <T extends javax.swing.JComponent> T left(T component) {
        component.setAlignmentX(0f);
        return component;
    }

    /**
     * Gives Swing the look of Nimbus in the colors of the palette. Not the look of the system: on Linux it asks GTK,
     * whose loop runs on the JavaFX thread that hangs, and the window would hang, too.
     */
    private static void useOwnLook() {
        try {
            Palette palette = Theme.palette();
            if (palette != null) {
                UIManager.put("control", awt(palette.color(PaletteRole.WINDOW_BACKGROUND)));
                UIManager.put("text", awt(palette.color(PaletteRole.UI_TEXT)));
                UIManager.put("nimbusLightBackground", awt(palette.color(PaletteRole.EDITOR_BACKGROUND)));
                UIManager.put("nimbusFocus", awt(palette.color(PaletteRole.ACCENT)));
                UIManager.put("nimbusSelectionBackground", awt(palette.color(PaletteRole.ACCENT)));
                UIManager.put("nimbusBase", awt(palette.color(PaletteRole.WINDOW_BACKGROUND)
                        .interpolate(javafx.scene.paint.Color.GRAY, 0.35)));
            }
            UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException | RuntimeException e) {
            // the look Swing has without it is fine, too
        }
    }

    private static java.awt.Color awt(javafx.scene.paint.Color color) {
        return new java.awt.Color((float) color.getRed(), (float) color.getGreen(), (float) color.getBlue());
    }

    // ---- Texts ----

    /** What happens: which plugin keeps the editor busy, for how long, and what of it runs where. */
    static String message(HangCulprit culprit, Duration busy) {
        long seconds = Math.max(1, busy.toSeconds());
        if (!culprit.isCertain()) {
            return Messages.get(MessageKey.HANG_SEVERAL, names(culprit), seconds);
        }
        return Messages.get(MessageKey.HANG_ONE, culprit.plugins().values().iterator().next(), seconds,
                where(culprit));
    }

    /** What of the plugin runs, and where, as a sentence. */
    static String where(HangCulprit culprit) {
        boolean web = culprit.kind().filter(kind -> kind == FxActivity.Kind.WEB).isPresent();
        if (culprit.place().isEmpty()) {
            return Messages.get(web ? MessageKey.HANG_WHERE_WEB_UNKNOWN : MessageKey.HANG_WHERE_UNKNOWN);
        }
        return Messages.get(web ? MessageKey.HANG_WHERE_WEB : MessageKey.HANG_WHERE_SLOT, culprit.place());
    }

    /** Why only a restart helps, and what it does. */
    static String why(HangCulprit culprit) {
        return Messages.get(culprit.isCertain() ? MessageKey.HANG_WHY_ONE : MessageKey.HANG_WHY_SEVERAL);
    }

    /** What happened, in short, for the note after the restart. */
    static String inShort(HangCulprit culprit) {
        boolean web = culprit.kind().filter(kind -> kind == FxActivity.Kind.WEB).isPresent();
        if (culprit.place().isEmpty()) {
            return Messages.get(web ? MessageKey.HANG_SHORT_WEB_UNKNOWN : MessageKey.HANG_SHORT_UNKNOWN);
        }
        return Messages.get(web ? MessageKey.HANG_SHORT_WEB : MessageKey.HANG_SHORT_SLOT, culprit.place());
    }

    /** The note when the plugin let go of the JavaFX thread by itself. */
    static String freedNotice(HangCulprit culprit, Duration busy) {
        long seconds = Math.max(1, busy.toSeconds());
        return culprit.isCertain()
                ? Messages.get(MessageKey.HANG_FREED, culprit.plugins().values().iterator().next(), seconds)
                : Messages.get(MessageKey.HANG_FREED_SEVERAL, names(culprit), seconds);
    }

    private static String names(HangCulprit culprit) {
        return culprit.plugins().values().stream().map(name -> Messages.get(MessageKey.HANG_NAME, name))
                .collect(Collectors.joining(", "));
    }

    /** The stack of the JavaFX thread, for the plugin's developer. */
    static String details(HangCulprit culprit) {
        StringBuilder text = new StringBuilder();
        culprit.stack().stream().limit(MAX_FRAMES).forEach(frame -> text.append("at ").append(frame).append('\n'));
        if (culprit.stack().size() > MAX_FRAMES) {
            text.append("…\n");
        }
        return text.toString();
    }
}
