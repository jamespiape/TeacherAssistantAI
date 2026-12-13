package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.Supplier;

/** Modern modal form window. Add fields with add(); the save action returns an error message or null. */
final class FormDialog extends JDialog {
    private final JPanel col = new JPanel();
    private final JLabel error = UI.label(" ", Font.PLAIN, 13, Theme.RED_FG);
    private final UI.Btn saveBtn;
    private Supplier<String> saveAction = () -> null;
    private boolean saved;
    private final JScrollPane scroll;

    FormDialog(Window owner, String title, String sub, String saveText) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Color.WHITE);
        root.setBorder(new EmptyBorder(24, 28, 18, 28));

        JPanel head = new JPanel(new GridLayout(2, 1, 0, 4));
        head.setOpaque(false);
        head.add(UI.label(title, Font.PLAIN, 22, Theme.INK));
        head.add(UI.muted(sub, 13));
        root.add(head, BorderLayout.NORTH);

        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        JPanel holder = new UI.ScrollPanel(new BorderLayout());
        holder.add(col, BorderLayout.NORTH);
        scroll = UI.scroll(holder);
        scroll.setBorder(new EmptyBorder(0, 0, 0, 6));
        root.add(scroll, BorderLayout.CENTER);

        saveBtn = new UI.Btn(saveText, null, UI.Btn.Style.PRIMARY);
        UI.Btn cancel = new UI.Btn("Cancel", null, UI.Btn.Style.SECONDARY);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(saveBtn);
        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setOpaque(false);
        south.add(error, BorderLayout.NORTH);
        south.add(buttons, BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        setContentPane(root);

        cancel.addActionListener(e -> dispose());
        saveBtn.addActionListener(e -> {
            String err = saveAction.get();
            if (err == null) { saved = true; dispose(); }
            else error.setText(err);
        });
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    void add(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        col.add(c);
        col.add(Box.createVerticalStrut(14));
    }

    /** Two fields side by side. */
    static JComponent pair(JComponent a, JComponent b) {
        JPanel p = new UI.Row(new GridLayout(1, 2, 14, 0));
        p.add(a);
        p.add(b);
        return p;
    }

    /** Runs when Save is pressed. Return null to close the window, or a message to show and keep it open. */
    void onSave(Supplier<String> action) { saveAction = action; }

    /** Shows the window and returns true if it was saved. */
    boolean open() { return open(580); }

    boolean open(int width) {
        pack();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(width, Math.min(getHeight() + 10, screen.height - 60));
        setLocationRelativeTo(getOwner());
        setVisible(true);
        return saved;
    }
}
