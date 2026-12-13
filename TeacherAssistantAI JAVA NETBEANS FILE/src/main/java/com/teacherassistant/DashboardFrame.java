package com.teacherassistant;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Line2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Main window: sidebar + top bar + pages. */
public class DashboardFrame extends JFrame {

    /** What pages need from the main window. */
    interface Shell {
        AuthService.User user();
        DocumentService docs();
        GeneratorService ai();
        AuditService audit();
        NotificationService notifications();
        SettingsService settings();
        EventService events();
        MaterialService materials();
        void go(String key);
        void showCalendar(java.time.LocalDate date);
        void open(DocumentService.Document d);
        void dataChanged();
        void checkOllama();
        void logout();
    }

    /** Pages that reload their data when shown. */
    interface Refreshable { void refresh(); }

    private final AuthService.User user;
    private final DocumentService docs = new DocumentService();
    private final GeneratorService ai = new GeneratorService();
    private final AuditService audit = new AuditService();
    private final NotificationService notifications = new NotificationService();
    private final SettingsService settings = new SettingsService();
    private NotificationBell bell;
    private javax.swing.Timer notifyTimer;
    private final EventService events = new EventService();
    private Boolean lastOllamaOnline = null;
    private final MaterialService materials = new MaterialService();
    private final CardLayout cards = new CardLayout();
    private final JPanel host = new JPanel(cards);
    private final Map<String, JComponent> pages = new LinkedHashMap<>();
    private final UI.Badge ollamaBadge = new UI.Badge("Checking Ollama\u2026", Theme.INFO_BG, Theme.MUTED);
    private Sidebar sidebar;
    private AssistantPage assistant;

    private final Shell shell = new Shell() {
        @Override public AuthService.User user() { return user; }
        @Override public DocumentService docs() { return docs; }
        @Override public GeneratorService ai() { return ai; }
        @Override public AuditService audit() { return audit; }
        @Override public NotificationService notifications() { return notifications; }
        @Override public SettingsService settings() { return settings; }
        @Override public EventService events() { return events; }
        @Override public MaterialService materials() { return materials; }
        @Override public void showCalendar(java.time.LocalDate date) { DashboardFrame.this.showCalendar(date); }
        @Override public void go(String key) { DashboardFrame.this.go(key); }
        @Override public void open(DocumentService.Document d) { DashboardFrame.this.open(d); }
        @Override public void dataChanged() { DashboardFrame.this.dataChanged(); }
        @Override public void checkOllama() { DashboardFrame.this.checkOllama(); }
        @Override public void logout() {
            audit.log(user, AuditService.ADMIN, "Logout", "USER", user.id(), user.email(), "Signed out");
            if (notifyTimer != null) notifyTimer.stop();
            new LoginFrame().setVisible(true);
            dispose();
        }
    };

    public DashboardFrame(AuthService.User user) {
        this.user = user;
        setTitle("Teacher Assistant AI | " + user.fullName());
        setIconImage(UI.appIcon());
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1320, 840);
        setMinimumSize(new Dimension(1100, 720));
        setLocationRelativeTo(null);
        setExtendedState(JFrame.MAXIMIZED_BOTH);   // always start maximized (size above is used when restored)

        JPanel root = new JPanel(new BorderLayout());
        setContentPane(root);
        sidebar = new Sidebar(user, this::go);
        root.add(sidebar, BorderLayout.WEST);

        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(Theme.BG);
        right.add(topBar(), BorderLayout.NORTH);
        host.setBackground(Theme.BG);
        right.add(host, BorderLayout.CENTER);
        root.add(right, BorderLayout.CENTER);

        assistant = new AssistantPage(shell);
        addPage("dashboard", new DashboardPage(shell));
        addPage("lesson", new GeneratorPage(shell, GeneratorPage.Kind.LESSON));
        addPage("syllabus", new GeneratorPage(shell, GeneratorPage.Kind.SYLLABUS));
        addPage("subjects", new SubjectsPage(shell));
        addPage("materials", new MaterialsPage(shell));
        addPage("calendar", new CalendarPage(shell));
        addPage("assistant", assistant);
        addPage("assessment", new GeneratorPage(shell, GeneratorPage.Kind.ASSESSMENT));
        addPage("audit", new AuditPage(shell));
        addPage("settings", new SettingsPage(shell));

        go("dashboard");
        checkOllama();

        // reminders: look for due events every 30 seconds (first check shortly after start-up)
        notifyTimer = new javax.swing.Timer(30_000, e -> checkNotifications());
        notifyTimer.setInitialDelay(2_500);
        notifyTimer.start();
        bell.refresh();
        SwingUtilities.invokeLater(this::showDisclaimerOnce);
    }

    /** First time a user signs in: the AI disclaimer must be read and accepted (then it is not shown again). */
    private void showDisclaimerOnce() {
        if (Disclaimer.accepted(settings, user.id())) return;
        FormDialog d = new FormDialog(this, Disclaimer.APP_TITLE, "Please read this once.", "I understand");
        JLabel text = UI.label("<html><body style='width:520px'>" + Disclaimer.APP_TEXT.replace("\n\n", "<br><br>").replace("\n", "<br>") + "</body></html>",
                Font.PLAIN, 14, Theme.INK);
        d.add(text);
        d.onSave(() -> {
            try {
                settings.set(user.id(), "disclaimer_accepted", "1");
                audit.log(user, AuditService.ADMIN, "Disclaimer accepted", "USER", user.id(), user.email(), "AI-generated content must be reviewed before use");
                return null;
            } catch (Exception e) {
                return e.getMessage() == null ? e.toString() : e.getMessage();
            }
        });
        d.open(640);
    }

    private JComponent topBar() {
        JPanel bar = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setColor(Theme.BORDER);
                g2.draw(new Line2D.Float(0, getHeight() - 0.5f, getWidth(), getHeight() - 0.5f));
            }
        };
        bar.setBackground(Color.WHITE);
        bar.setPreferredSize(new Dimension(0, 76));
        bar.setBorder(BorderFactory.createEmptyBorder(0, 36, 0, 36));

        JPanel left = new JPanel(new GridLayout(2, 1, 0, 2));
        left.setOpaque(false);
        left.setBorder(BorderFactory.createEmptyBorder(16, 0, 16, 0));
        left.add(UI.label("AI-Based Teacher Assistant", Font.BOLD, 13, Theme.INK));
        left.add(UI.muted("Lesson Planning and Syllabus", 12));
        bar.add(left, BorderLayout.WEST);

        JPanel r = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 19));
        r.setOpaque(false);
        bell = new NotificationBell(shell, this::openNotification);
        r.add(bell);
        r.add(ollamaBadge);
        r.add(UI.muted(LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)), 13));
        bar.add(r, BorderLayout.EAST);
        return bar;
    }

    private void addPage(String key, JComponent page) {
        pages.put(key, page);
        host.add(page, key);
    }

    private void go(String key) {
        JComponent p = pages.get(key);
        if (p == null) return;
        if (p instanceof Refreshable r) r.refresh();
        cards.show(host, key);
        sidebar.select(key);
    }

    private void open(DocumentService.Document d) {
        String key = switch (d.type()) {
            case "SYLLABUS" -> "syllabus";
            case "ASSESSMENT" -> "assessment";
            default -> "lesson";
        };
        if (pages.get(key) instanceof GeneratorPage gp) gp.load(d);
        go(key);
    }

    private void showCalendar(java.time.LocalDate date) {
        if (pages.get("calendar") instanceof CalendarPage cp) cp.showDate(date);
        go("calendar");
    }

    private void dataChanged() {
        for (JComponent p : pages.values()) if (p instanceof Refreshable r) r.refresh();
        checkNotifications();   // an event that was just added may already be due
        bell.refresh();
    }

    /** Creates reminders that are due, shows pop-ups for the new ones, and updates the bell. */
    private void checkNotifications() {
        new SwingWorker<java.util.List<NotificationService.Notification>, Void>() {
            @Override protected java.util.List<NotificationService.Notification> doInBackground() {
                try { return notifications.check(user.id(), events, audit, java.time.LocalDateTime.now()); }
                catch (Exception e) { return java.util.List.of(); }
            }
            @Override protected void done() {
                try {
                    java.util.List<NotificationService.Notification> created = get();
                    boolean popup = notifications.flag(user.id(), "notify_popup", true);
                    boolean sound = notifications.flag(user.id(), "notify_sound", true);
                    if (popup) {
                        int shown = 0;
                        for (NotificationService.Notification n : created) {
                            if (shown++ == 3) {
                                Toast.show("+" + (created.size() - 3) + " more reminders", "Click the bell to see all of them.", null);
                                break;
                            }
                            Toast.show(n.title(), n.message(), () -> openNotification(n));
                        }
                        if (!created.isEmpty() && sound) Toolkit.getDefaultToolkit().beep();
                    }
                    bell.refresh();
                } catch (Exception ignored) { }
            }
        }.execute();
    }

    /** Opens whatever a notification is about (event day in the calendar, or the audit review). */
    private void openNotification(NotificationService.Notification n) {
        try { notifications.markRead(user.id(), n.id()); } catch (Exception ignored) { }
        setState(java.awt.Frame.NORMAL);
        toFront();
        if (NotificationService.AUDIT.equals(n.kind())) go("audit");
        else if (!n.refDate().isEmpty()) {
            try { showCalendar(java.time.LocalDate.parse(n.refDate())); } catch (Exception e) { go("calendar"); }
        }
        bell.refresh();
    }

    private void checkOllama() {
        ollamaBadge.setText("Checking Ollama\u2026");
        ollamaBadge.tone(Theme.INFO_BG, Theme.MUTED);
        new SwingWorker<GeneratorService.ConnectionInfo, Void>() {
            @Override protected GeneratorService.ConnectionInfo doInBackground() { return ai.check(); }
            @Override protected void done() {
                try {
                    GeneratorService.ConnectionInfo info = get();
                    if (lastOllamaOnline == null || lastOllamaOnline != info.online()) {
                        lastOllamaOnline = info.online();
                        audit.log(user, AuditService.SYSTEM, info.online() ? "Ollama connected" : "Ollama unreachable", "SERVICE", null, "Ollama (localhost:11434)",
                                info.online() ? info.models().size() + " model(s) available; using " + ai.getModel() : "AI features will fall back to templates until Ollama is started",
                                info.online() ? AuditService.OK : AuditService.FAILED);
                    }
                    if (info.online()) {
                        if (!info.models().isEmpty() && !info.models().contains(ai.getModel())) ai.setModel(info.models().get(0));
                        ollamaBadge.setText("Ollama connected \u00B7 " + ai.getModel());
                        ollamaBadge.tone(Theme.GREEN_BG, Theme.GREEN_FG);
                    } else {
                        ollamaBadge.setText("Ollama disconnected");
                        ollamaBadge.tone(Theme.AMBER_BG, Theme.AMBER_FG);
                    }
                    assistant.setConnection(info);
                } catch (Exception ignored) { }
            }
        }.execute();
    }
}
