package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.DefaultCaret;
import javax.swing.text.html.HTMLEditorKit;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Chat with the local model. Conversations are kept while the app is open. */
final class AssistantPage extends JPanel {

    private static final class Conv {
        String title = "New conversation";
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        final List<String[]> msgs = new ArrayList<>();   // {role, content}
    }

    private final DashboardFrame.Shell shell;
    private final GeneratorService ai;
    private final List<Conv> convs = new ArrayList<>();
    private Conv current;
    private boolean busy = false;
    private boolean updatingModels = false;
    private final AtomicBoolean stop = new AtomicBoolean(false);

    private final UI.Combo modelCombo = new UI.Combo(new String[0]);
    private final UI.Badge statusBadge = new UI.Badge("Checking\u2026", Theme.INFO_BG, Theme.MUTED);
    private final JEditorPane chat = new JEditorPane();
    private final UI.HintArea input = new UI.HintArea("Ask about a lesson, teaching strategy, or classroom activity\u2026");
    private final JLabel hint = UI.muted("Enter to send, Shift+Enter for a new line", 12);
    private final UI.Btn sendBtn = new UI.Btn("Send", "send", UI.Btn.Style.PRIMARY);
    private final UI.Btn copyBtn = new UI.Btn("Copy", "copy", UI.Btn.Style.SECONDARY).compact();
    private final UI.Btn regenBtn = new UI.Btn("Regenerate", "refresh", UI.Btn.Style.SECONDARY).compact();
    private final JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    private final JPanel convList = new JPanel();

    AssistantPage(DashboardFrame.Shell shell) {
        this.shell = shell;
        this.ai = shell.ai();
        setLayout(new BorderLayout(0, 20));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(30, 36, 26, 36));
        add(UI.pageHeader("AI tools / Teacher assistant", "A thinking partner for your teaching",
                "Explore strategies, adapt activities, and plan with your local model.", null), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.add(modelBar(), BorderLayout.NORTH);
        JPanel main = new JPanel(new BorderLayout(18, 0));
        main.setOpaque(false);
        main.add(conversationsCard(), BorderLayout.WEST);
        main.add(chatCard(), BorderLayout.CENTER);
        body.add(main, BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);

        newConversation();
        setConnection(new GeneratorService.ConnectionInfo(false, List.of()));
        statusBadge.setText("Checking\u2026");
        statusBadge.tone(Theme.INFO_BG, Theme.MUTED);
    }

    // ------------------------------------------------------------------ UI

    private JComponent modelBar() {
        UI.Card c = new UI.Card(new BorderLayout());
        c.setBorder(new EmptyBorder(10, 16, 10, 16));
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setOpaque(false);
        JLabel lab = UI.label("Local model", Font.PLAIN, 13, Theme.INK);
        lab.setIcon(Icons.get("chip", 18, Theme.INK));
        lab.setIconTextGap(10);
        modelCombo.setPreferredSize(new Dimension(220, 40));
        modelCombo.addActionListener(e -> {
            if (!updatingModels && modelCombo.getSelectedItem() != null) {
                String old = ai.getModel(), now = modelCombo.getSelectedItem().toString();
                ai.setModel(now);
                if (!old.equals(now))
                    shell.audit().log(shell.user(), AuditService.ADMIN, "AI model changed", "SETTING", null, "Ollama model", AuditService.changes("model", old, now));
            }
        });
        left.add(lab); left.add(modelCombo); left.add(statusBadge);
        c.add(left, BorderLayout.WEST);
        UI.Btn check = new UI.Btn("Check connection", "sliders", UI.Btn.Style.SECONDARY);
        check.addActionListener(e -> shell.checkOllama());
        JPanel right = new JPanel(new GridBagLayout());
        right.setOpaque(false);
        right.add(check);
        c.add(right, BorderLayout.EAST);
        return c;
    }

    private JComponent conversationsCard() {
        UI.Card c = new UI.Card(new BorderLayout(0, 12));
        c.setBorder(new EmptyBorder(18, 16, 14, 16));
        c.setPreferredSize(new Dimension(280, 10));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JLabel title = UI.label("Conversations", Font.BOLD, 17, Theme.INK);
        title.setAlignmentX(LEFT_ALIGNMENT);
        top.add(title);
        top.add(Box.createVerticalStrut(12));
        UI.Btn nw = new UI.Btn("New conversation", "plus", UI.Btn.Style.PRIMARY);
        nw.addActionListener(e -> { if (!busy) newConversation(); });
        JPanel nwWrap = new UI.Row(new BorderLayout());
        nwWrap.add(nw, BorderLayout.CENTER);
        top.add(nwWrap);
        top.add(Box.createVerticalStrut(14));
        JLabel hist = UI.label("THIS SESSION", Font.PLAIN, 11, Theme.MUTED);
        hist.setAlignmentX(LEFT_ALIGNMENT);
        top.add(hist);
        c.add(top, BorderLayout.NORTH);

        convList.setOpaque(false);
        convList.setLayout(new BoxLayout(convList, BoxLayout.Y_AXIS));
        JPanel holder = new UI.ScrollPanel(new BorderLayout());
        holder.add(convList, BorderLayout.NORTH);
        c.add(UI.scroll(holder), BorderLayout.CENTER);
        c.add(UI.muted("<html><body style='width:196px'>Conversations are kept while the app is open. Avoid entering personal student information.</body></html>", 11), BorderLayout.SOUTH);
        return c;
    }

    private JComponent chatCard() {
        UI.Card c = new UI.Card(new BorderLayout(0, 10));
        c.setBorder(new EmptyBorder(14, 16, 16, 16));

        HTMLEditorKit kit = new HTMLEditorKit();
        kit.getStyleSheet().addRule("body { font-family: '" + Theme.FAMILY + "'; font-size: 13pt; color: #14284B; margin: 6px 8px; }");
        chat.setEditorKit(kit);
        chat.setContentType("text/html");
        chat.setEditable(false);
        chat.setBackground(Color.WHITE);
        ((DefaultCaret) chat.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        c.add(UI.scroll(chat), BorderLayout.CENTER);

        // composer
        JPanel south = new JPanel(new BorderLayout(0, 10));
        south.setOpaque(false);
        actions.setOpaque(false);
        actions.add(copyBtn);
        actions.add(regenBtn);
        actions.setVisible(false);
        south.add(actions, BorderLayout.NORTH);

        UI.Card composer = new UI.Card(new BorderLayout(0, 6));
        composer.arc(14).line(Theme.BORDER_STRONG);
        composer.setBorder(new EmptyBorder(8, 8, 10, 12));
        input.setLineWrap(true);
        input.setWrapStyleWord(true);
        input.setOpaque(false);
        input.setRows(2);
        input.setFont(Theme.font(Font.PLAIN, 14));
        input.setForeground(Theme.INK);
        input.setCaretColor(Theme.INK);
        input.setBorder(new EmptyBorder(6, 8, 6, 8));
        JScrollPane isp = UI.scroll(input);
        composer.add(isp, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.setBorder(new EmptyBorder(0, 8, 0, 0));
        bottom.add(hint, BorderLayout.WEST);
        bottom.add(sendBtn, BorderLayout.EAST);
        composer.add(bottom, BorderLayout.SOUTH);
        south.add(composer, BorderLayout.CENTER);
        c.add(south, BorderLayout.SOUTH);

        InputMap im = input.getInputMap();
        im.put(KeyStroke.getKeyStroke("ENTER"), "send");
        im.put(KeyStroke.getKeyStroke("shift ENTER"), "insert-break");
        input.getActionMap().put("send", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { send(); }
        });
        sendBtn.addActionListener(e -> { if (busy) stop.set(true); else send(); });
        copyBtn.addActionListener(e -> copyLast());
        regenBtn.addActionListener(e -> regenerate());
        return c;
    }

    // ---------------------------------------------------------- connection

    void setConnection(GeneratorService.ConnectionInfo info) {
        updatingModels = true;
        modelCombo.removeAllItems();
        List<String> models = new ArrayList<>(info.models());
        if (!models.contains(ai.getModel())) models.add(0, ai.getModel());
        for (String m : models) modelCombo.addItem(m);
        modelCombo.setSelectedItem(ai.getModel());
        updatingModels = false;
        if (info.online()) {
            statusBadge.setText("Ollama connected");
            statusBadge.tone(Theme.GREEN_BG, Theme.GREEN_FG);
            hint.setText("Enter to send, Shift+Enter for a new line");
        } else {
            statusBadge.setText("Ollama disconnected");
            statusBadge.tone(Theme.AMBER_BG, Theme.AMBER_FG);
            hint.setText("Ollama is not running. Start it, then press Check connection.");
        }
    }

    // -------------------------------------------------------- conversations

    private void newConversation() {
        Conv c = new Conv();
        convs.add(0, c);
        select(c);
    }

    private void select(Conv c) {
        current = c;
        rebuildList();
        render();
    }

    private void rebuildList() {
        convList.removeAll();
        for (Conv c : convs) {
            boolean sel = c == current;
            UI.Card row = new UI.Card(new GridLayout(2, 1, 0, 2));
            row.fill(sel ? Theme.INFO_BG : null).line(null).arc(10);
            row.setBorder(new EmptyBorder(10, 12, 10, 12));
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            String t = c.title.length() > 30 ? c.title.substring(0, 29) + "\u2026" : c.title;
            row.add(UI.label(t, sel ? Font.BOLD : Font.PLAIN, 13, Theme.INK));
            row.add(UI.muted(c.msgs.size() / 2 + " exchange" + (c.msgs.size() / 2 == 1 ? "" : "s") + " \u00B7 " + c.time, 11));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
            row.setAlignmentX(LEFT_ALIGNMENT);
            row.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { if (!busy) select(c); }
                @Override public void mouseEntered(MouseEvent e) { if (c != current) row.fill(Theme.HOVER); }
                @Override public void mouseExited(MouseEvent e) { if (c != current) row.fill(null); }
            });
            convList.add(row);
            convList.add(Box.createVerticalStrut(4));
        }
        convList.revalidate();
        convList.repaint();
    }

    // ------------------------------------------------------------- chatting

    private void send() {
        String text = input.getText().trim();
        if (text.isEmpty() || busy) return;
        if (current.msgs.isEmpty()) current.title = text.length() > 40 ? text.substring(0, 40) : text;
        current.msgs.add(new String[]{"user", text});
        current.msgs.add(new String[]{"assistant", ""});
        input.setText("");
        run();
    }

    private void regenerate() {
        if (busy || current.msgs.isEmpty()) return;
        String[] last = current.msgs.get(current.msgs.size() - 1);
        if (!last[0].equals("assistant")) return;
        last[1] = "";
        run();
    }

    private void run() {
        final Conv conv = current;
        final String[] target = conv.msgs.get(conv.msgs.size() - 1);
        List<String[]> history = new ArrayList<>(conv.msgs.subList(0, conv.msgs.size() - 1));
        stop.set(false);
        final long t0 = System.currentTimeMillis();
        setBusy(true);
        rebuildList();
        render();
        new SwingWorker<Void, String>() {
            Exception error;
            @Override protected Void doInBackground() {
                try { ai.chat(history, 1500, chunk -> publish(chunk), stop::get); }
                catch (Exception e) { error = e; }
                return null;
            }
            @Override protected void process(List<String> chunks) {
                for (String s : chunks) target[1] += s;
                if (conv == current) render();
            }
            @Override protected void done() {
                String outcome = "completed", st = AuditService.OK;
                if (error != null) {
                    String msg = error.getMessage() == null ? error.toString() : error.getMessage();
                    target[1] += (target[1].isEmpty() ? "" : "\n\n") + "(" + msg + ")";
                    outcome = "failed (" + msg + ")";
                    st = AuditService.FAILED;
                } else {
                    target[1] = GeneratorService.cleanText(target[1]);
                    if (stop.get()) { outcome = "stopped by the user"; st = AuditService.INFO; }
                }
                // the conversation text itself is never written to the audit log
                shell.audit().log(shell.user(), AuditService.TRANSACTION, "AI chat", "CHAT", null, conv.title,
                        "model " + ai.getModel() + "; " + outcome + "; reply " + target[1].length() + " characters; "
                                + Math.round((System.currentTimeMillis() - t0) / 1000.0) + " s", st);
                setBusy(false);
                if (conv == current) render();
            }
        }.execute();
    }

    private void setBusy(boolean b) {
        busy = b;
        sendBtn.setText(b ? "Stop" : "Send");
        sendBtn.setIconName(b ? "stop" : "send");
    }

    private void copyLast() {
        for (int i = current.msgs.size() - 1; i >= 0; i--) {
            if (current.msgs.get(i)[0].equals("assistant")) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(current.msgs.get(i)[1]), null);
                hint.setText("Copied to clipboard");
                return;
            }
        }
    }

    // ------------------------------------------------------------ rendering

    private void render() {
        StringBuilder sb = new StringBuilder("<html><body>");
        if (current.msgs.isEmpty()) {
            sb.append("<br><br><p align='center'><font size='5' color='#14284B'>What are you planning?</font></p>")
              .append("<p align='center'><font color='#6B7A90'>Try asking:</font></p>")
              .append("<p align='center'><font color='#6B7A90'>\u201CHow can I use think-pair-share in a 60-minute science lesson?\u201D<br>")
              .append("\u201CGive me three exit-ticket ideas for fractions.\u201D<br>")
              .append("\u201CHow do I make inquiry activities accessible for struggling readers?\u201D</font></p>");
        }
        for (int i = 0; i < current.msgs.size(); i++) {
            String[] m = current.msgs.get(i);
            if (m[0].equals("user")) {
                sb.append("<table width='100%' cellpadding='12' cellspacing='0'><tr><td bgcolor='#E8EEF6'>")
                  .append("<font size='2' color='#4A5B75'><b>YOU</b></font><br>").append(md(m[1])).append("</td></tr></table><br>");
            } else {
                sb.append("<p><b>Teacher Assistant</b> <font size='2' color='#6B7A90'>&nbsp;").append(esc(ai.getModel())).append("</font></p>");
                boolean last = i == current.msgs.size() - 1;
                if (m[1].isEmpty() && last && busy) sb.append("<p><font color='#6B7A90'>Thinking\u2026</font></p>");
                else sb.append("<div>").append(md(m[1])).append("</div>");
                sb.append("<br>");
            }
        }
        sb.append("</body></html>");
        chat.setText(sb.toString());
        SwingUtilities.invokeLater(() -> chat.setCaretPosition(chat.getDocument().getLength()));

        boolean lastIsAssistant = !current.msgs.isEmpty() && current.msgs.get(current.msgs.size() - 1)[0].equals("assistant");
        actions.setVisible(lastIsAssistant && !busy);
        if (!busy) rebuildList();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Very small markdown to HTML converter (bold, bullets, headings). */
    private static String md(String s) {
        StringBuilder out = new StringBuilder();
        for (String line : esc(s).split("\n", -1)) {
            String t = line.strip();
            if (t.startsWith("#")) {
                out.append("<b>").append(t.replaceAll("^#+\\s*", "")).append("</b>");
            } else if (t.startsWith("* ") || t.startsWith("- ") || t.startsWith("\u2022 ")) {
                out.append("&nbsp;&nbsp;&bull;&nbsp;").append(boldify(t.substring(2)));
            } else {
                out.append(boldify(line));
            }
            out.append("<br>");
        }
        return out.toString();
    }

    private static String boldify(String s) {
        return s.replaceAll("\\*\\*([^*]+)\\*\\*", "<b>$1</b>");
    }
}
