package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/** One page used for lesson plans, syllabi and assessments: settings on the left, live editor on the right. */
final class GeneratorPage extends JPanel implements DashboardFrame.Refreshable {

    enum Kind {
        LESSON("LESSON_PLAN", "Lesson plan", "Lesson plans", "AI tools / Lesson plans",
                "Plan every lesson with clarity", "Draft a lesson plan in your school's format: objectives, subject matter, procedure, evaluation, and assignment.",
                "Lesson plan settings", "Generate lesson plan"),
        SYLLABUS("SYLLABUS", "Syllabus", "Syllabi", "AI tools / Syllabi",
                "Build a syllabus students can follow", "Draft a complete course syllabus in the standard format, with outcomes, learning plan, policies, and grading tables.",
                "Syllabus settings", "Generate syllabus"),
        ASSESSMENT("ASSESSMENT", "Assessment", "Assessments", "AI tools / Assessment builder",
                "Check understanding with purpose", "Create a balanced assessment aligned with your lesson objectives.",
                "Assessment settings", "Generate assessment");

        final String type, one, many, crumb, title, sub, settings, action;

        Kind(String type, String one, String many, String crumb, String title, String sub, String settings, String action) {
            this.type = type; this.one = one; this.many = many; this.crumb = crumb;
            this.title = title; this.sub = sub; this.settings = settings; this.action = action;
        }
    }

    private final DashboardFrame.Shell shell;
    private final Kind kind;
    private final DocumentService docs;
    private final GeneratorService ai;

    private final Map<String, JTextComponent> texts = new LinkedHashMap<>();
    private final Map<String, JComboBox<String>> combos = new LinkedHashMap<>();
    private final List<JCheckBox> checks = new ArrayList<>();
    private JCheckBox detailCheck;
    private static final String[] WEEKDAYS = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
    private final List<JCheckBox> dayChecks = new ArrayList<>();

    private final UI.HintArea editor = new UI.HintArea("Your document will appear here. Fill in the settings and press Generate.");
    private final UI.Field titleField = new UI.Field("");
    private final JLabel metaLabel = UI.muted("Unsaved draft", 12);
    private final JLabel statusLabel = UI.muted("", 13);
    private final UI.Btn genBtn;
    private final UI.Btn saveBtn = new UI.Btn("Save", "save", UI.Btn.Style.PRIMARY);
    private final UI.Btn pdfBtn = new UI.Btn("PDF", "pdf", UI.Btn.Style.SECONDARY);
    private final UI.Btn copyBtn = new UI.Btn("Copy", "copy", UI.Btn.Style.SECONDARY);
    private final UI.Btn stopBtn = new UI.Btn("Stop", "stop", UI.Btn.Style.SECONDARY);
    private final UI.Btn toggleBtn;
    private final UI.Btn deleteBtn = new UI.Btn("Delete", "trash", UI.Btn.Style.SECONDARY);
    private final UI.Btn libPdf = new UI.Btn("Open PDF", "pdf", UI.Btn.Style.PRIMARY).compact();
    private final UI.Btn libEdit = new UI.Btn("Edit", "edit", UI.Btn.Style.SECONDARY).compact();
    private final UI.Btn libDel = new UI.Btn("Delete", "trash", UI.Btn.Style.SECONDARY).compact();
    private final CardLayout views = new CardLayout();
    private final JPanel viewHost = new JPanel(views);
    private final JTable table = new JTable();
    private final List<DocumentService.Document> libraryDocs = new ArrayList<>();

    private Integer currentId = null;
    private long genStart = 0;
    private String savedTitle = null, savedContent = null;   // what is stored in the database (for the change log)
    private String[] meta = null;               // subject, grade, topic of the document in the editor
    private boolean showingLibrary = false;
    private boolean busy = false;
    private final AtomicBoolean stop = new AtomicBoolean(false);
    private javax.swing.Timer flashTimer;

    GeneratorPage(DashboardFrame.Shell shell, Kind kind) {
        this.shell = shell;
        this.kind = kind;
        this.docs = shell.docs();
        this.ai = shell.ai();
        this.genBtn = new UI.Btn(kind.action, "sparkle", UI.Btn.Style.PRIMARY);
        this.toggleBtn = new UI.Btn("Saved " + kind.many.toLowerCase(), "folder", UI.Btn.Style.SECONDARY);

        setLayout(new BorderLayout(0, 22));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(30, 36, 26, 36));
        add(UI.pageHeader(kind.crumb, kind.title, kind.sub, toggleBtn), BorderLayout.NORTH);

        viewHost.setOpaque(false);
        viewHost.add(buildWorkspace(), "work");
        viewHost.add(buildLibrary(), "lib");
        add(viewHost, BorderLayout.CENTER);

        toggleBtn.addActionListener(e -> showLibrary(!showingLibrary));
        genBtn.addActionListener(e -> startGeneration());
        stopBtn.addActionListener(e -> stop.set(true));
        saveBtn.addActionListener(e -> save());
        pdfBtn.addActionListener(e -> exportPdf());
        copyBtn.addActionListener(e -> copy());
        stopBtn.setVisible(false);
        deleteBtn.setVisible(false);
        deleteBtn.addActionListener(e -> deleteCurrent());
    }

    // ------------------------------------------------------------ workspace

    private JComponent buildWorkspace() {
        JPanel work = new JPanel(new BorderLayout(20, 0));
        work.setOpaque(false);

        // left: settings
        UI.Card left = new UI.Card(new BorderLayout(0, 14));
        left.setBorder(new EmptyBorder(20, 20, 20, 20));
        left.setPreferredSize(new Dimension(360, 10));
        JPanel leftHead = new JPanel(new BorderLayout());
        leftHead.setOpaque(false);
        leftHead.add(UI.label(kind.settings, Font.BOLD, 18, Theme.INK), BorderLayout.WEST);
        UI.Btn clearBtn = new UI.Btn("Clear fields", "close", UI.Btn.Style.GHOST).compact();
        clearBtn.setToolTipText("Empty the form to start a new document");
        clearBtn.addActionListener(e -> clearForm());
        leftHead.add(clearBtn, BorderLayout.EAST);
        left.add(leftHead, BorderLayout.NORTH);

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        buildForm(col);
        JPanel holder = new UI.ScrollPanel(new BorderLayout());
        holder.add(col, BorderLayout.NORTH);
        JScrollPane sp = UI.scroll(holder);
        sp.setBorder(new EmptyBorder(0, 0, 0, 4));
        left.add(sp, BorderLayout.CENTER);
        JPanel genWrap = new JPanel(new BorderLayout());
        genWrap.setOpaque(false);
        genWrap.add(genBtn, BorderLayout.CENTER);
        left.add(genWrap, BorderLayout.SOUTH);
        work.add(left, BorderLayout.WEST);

        // right: banner + toolbar + editor
        JPanel right = new JPanel(new BorderLayout(0, 12));
        right.setOpaque(false);
        JPanel north = new JPanel();
        north.setOpaque(false);
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));
        north.add(new UI.Row(new BorderLayout()) {{ add(banner(), BorderLayout.CENTER); }});
        north.add(Box.createVerticalStrut(12));
        north.add(toolbar());
        right.add(north, BorderLayout.NORTH);
        right.add(editorCard(), BorderLayout.CENTER);
        work.add(right, BorderLayout.CENTER);
        return work;
    }

    private JComponent banner() {
        UI.Card b = new UI.Card(new BorderLayout(12, 0));
        b.fill(Theme.INFO_BG).line(null).arc(12);
        b.setBorder(new EmptyBorder(12, 16, 12, 16));
        JLabel ic = new JLabel(Icons.get("info", 18, Theme.INK));
        ic.setVerticalAlignment(SwingConstants.TOP);
        b.add(ic, BorderLayout.WEST);
        JPanel t = new JPanel(new GridLayout(2, 1, 0, 2));
        t.setOpaque(false);
        t.add(UI.label("AI-generated draft", Font.BOLD, 13, Theme.INK));
        t.add(UI.muted("Made by your local model. Review and adapt it before using it in class.", 12));
        b.add(t, BorderLayout.CENTER);
        return b;
    }

    private JComponent toolbar() {
        JPanel bar = new UI.Row(new BorderLayout());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(saveBtn); buttons.add(pdfBtn); buttons.add(copyBtn); buttons.add(deleteBtn); buttons.add(stopBtn);
        bar.add(buttons, BorderLayout.WEST);
        bar.add(statusLabel, BorderLayout.EAST);
        return bar;
    }

    private JComponent editorCard() {
        UI.Card ed = new UI.Card(new BorderLayout(0, 14));
        ed.setBorder(new EmptyBorder(18, 22, 20, 22));
        JPanel head = new JPanel(new BorderLayout(0, 12));
        head.setOpaque(false);
        JPanel row1 = new JPanel(new BorderLayout());
        row1.setOpaque(false);
        row1.add(new UI.Badge("Edit mode", Theme.INFO_BG, Theme.INK), BorderLayout.WEST);
        row1.add(metaLabel, BorderLayout.EAST);
        head.add(row1, BorderLayout.NORTH);
        head.add(UI.group("Document title", titleField), BorderLayout.CENTER);
        ed.add(head, BorderLayout.NORTH);
        editor.setFont(Theme.font(Font.PLAIN, 14));
        ed.add(UI.areaBox(editor, 0), BorderLayout.CENTER);
        return ed;
    }

    // ----------------------------------------------------------------- form

    private void buildForm(JPanel col) {
        switch (kind) {
            case LESSON -> {
                field(col, "Subject", true, SyllabusDefaults.LESSON_SUBJECT);
                field(col, "Grade / level", true, SyllabusDefaults.LESSON_GRADE);
                field(col, "Lesson title", true, SyllabusDefaults.LESSON_TOPIC);
                field(col, "Reference", false, SyllabusDefaults.LESSON_REFERENCE);
                field(col, "Materials", false, SyllabusDefaults.LESSON_MATERIALS);
                area(col, "Concept", 3, SyllabusDefaults.LESSON_CONCEPT, "Leave blank and the AI writes it.");
                area(col, "Learning objectives", 4, SyllabusDefaults.LESSON_OBJECTIVES, "One objective per line. Leave blank and the AI writes three.");
                combo(col, "Lesson format", false, "Reading / Literature (Pre-, During-, Post-Reading)",
                        "Reading / Literature (Pre-, During-, Post-Reading)", "General (Presentation, Discussion, Application)");
                area(col, "Evaluation activity", 6, SyllabusDefaults.LESSON_EVALUATION, "Leave blank and the AI designs a group activity.");
                area(col, "Assignment", 3, SyllabusDefaults.LESSON_ASSIGNMENT, "Leave blank and the AI writes one.");
                area(col, "Additional requirements", 2, "", null);
            }
            case SYLLABUS -> {
                UI.Btn profile = new UI.Btn("Institution profile\u2026", "library", UI.Btn.Style.SECONDARY);
                profile.addActionListener(e -> SyllabusProfileDialog.open(SwingUtilities.getWindowAncestor(this), shell));
                JPanel pw = new JPanel(new BorderLayout());
                pw.setOpaque(false);
                pw.add(profile, BorderLayout.CENTER);
                pw.setAlignmentX(Component.LEFT_ALIGNMENT);
                put(col, pw);
                put(col, UI.muted("<html><body style='width:245px'>Vision, mission, program outcomes, policies, grading, and signatories come from your institution profile.</body></html>", 12));
                field(col, "Course code", true, SyllabusDefaults.COURSE_CODE);
                field(col, "Course title", true, SyllabusDefaults.COURSE_TITLE);
                field(col, "Credits", false, SyllabusDefaults.COURSE_CREDITS);
                area(col, "Course description", 3, SyllabusDefaults.COURSE_DESCRIPTION, "Leave blank and the AI writes it.");
                field(col, "SDG focus", false, SyllabusDefaults.SDG);
                field(col, "Contact hours / week", false, SyllabusDefaults.HOURS);
                daysPicker(col);
                field(col, "Time", false, "");
                field(col, "Consultation hours", false, SyllabusDefaults.CONSULTATION);
                field(col, "Pre-requisite", false, SyllabusDefaults.PREREQUISITE);
                area(col, "Course outcomes and indicators", 8, SyllabusDefaults.COURSE_OUTCOMES,
                        "One outcome per line; the \u2022 lines under it are its indicators. Outcomes without indicators get AI-written ones.");
                area(col, "Units and examinations", 8, SyllabusDefaults.UNITS,
                        "One per line: label | topics | hours. For an examination write: EXAM | name | dates.");
                area(col, "References", 3, SyllabusDefaults.REFERENCES, "One reference per line.");
                detailCheck = UI.check("AI writes the learning plan details (slower)", true);
                put(col, detailCheck);
                area(col, "Additional requirements", 2, "", null);
            }
            case ASSESSMENT -> {
                field(col, "Subject", true, "Science");
                field(col, "Topic", true, "Cell structure and function");
                field(col, "Grade / year", true, "Grade 7");
                JPanel boxes = new JPanel();
                boxes.setOpaque(false);
                boxes.setLayout(new BoxLayout(boxes, BoxLayout.Y_AXIS));
                for (String t : new String[]{"Multiple choice", "True / False", "Identification", "Essay"}) {
                    JCheckBox c = UI.check(t, !t.equals("Essay"));
                    checks.add(c);
                    boxes.add(c);
                    boxes.add(Box.createVerticalStrut(8));
                }
                put(col, UI.group("Question types *", boxes));
                combo(col, "Difficulty", false, "Medium", "Easy", "Medium", "Hard", "Mixed");
                field(col, "Number of items", false, "10");
                area(col, "Additional requirements", 3, "");
            }
        }
    }

    private void put(JPanel col, JComponent c) {
        col.add(c);
        col.add(Box.createVerticalStrut(14));
    }

    private void field(JPanel col, String label, boolean req, String initial) {
        UI.Field f = new UI.Field(initial);
        texts.put(label, f);
        put(col, UI.group(label + (req ? " *" : ""), f));
    }

    /** Class days as check boxes (Monday ... Sunday) instead of typed text. */
    private void daysPicker(JPanel col) {
        JPanel boxes = new JPanel(new GridLayout(0, 2, 10, 6));
        boxes.setOpaque(false);
        for (String d : WEEKDAYS) {
            JCheckBox c = UI.check(d, d.equals("Monday") || d.equals("Wednesday"));
            dayChecks.add(c);
            boxes.add(c);
        }
        put(col, UI.group("Days", boxes));
    }

    /** "Monday", "Monday & Wednesday", "Monday, Wednesday & Friday"; empty when nothing is checked. */
    private String selectedDays() {
        List<String> d = new ArrayList<>();
        for (JCheckBox c : dayChecks) if (c.isSelected()) d.add(c.getText());
        if (d.size() <= 1) return String.join("", d);
        return String.join(", ", d.subList(0, d.size() - 1)) + " & " + d.get(d.size() - 1);
    }

    private void area(JPanel col, String label, int rows, String initial) { area(col, label, rows, initial, null); }

    private void area(JPanel col, String label, int rows, String initial, String hint) {
        JTextArea a = new JTextArea(initial);
        texts.put(label, a);
        JComponent body = UI.areaBox(a, rows);
        if (hint != null) {
            JPanel w = new JPanel(new BorderLayout(0, 4));
            w.setOpaque(false);
            w.add(body, BorderLayout.CENTER);
            w.add(UI.muted("<html><body style='width:245px'>" + hint + "</body></html>", 12), BorderLayout.SOUTH);
            body = w;
        }
        put(col, UI.group(label, body));
    }

    /** Empties every field of the form so a new document can be started from scratch. */
    private void clearForm() {
        for (JTextComponent c : texts.values()) c.setText("");
        for (JComboBox<String> c : combos.values()) if (c.getItemCount() > 0) c.setSelectedIndex(0);
        for (JCheckBox c : dayChecks) c.setSelected(false);
        if (detailCheck != null) detailCheck.setSelected(true);
    }

    private void combo(JPanel col, String label, boolean req, String selected, String... items) {
        UI.Combo c = new UI.Combo(items);
        c.setSelectedItem(selected);
        combos.put(label, c);
        put(col, UI.group(label + (req ? " *" : ""), c));
    }

    private String t(String key) { JTextComponent c = texts.get(key); return c == null ? "" : c.getText().trim(); }
    private String c(String key) { JComboBox<String> c = combos.get(key); return c == null || c.getSelectedItem() == null ? "" : c.getSelectedItem().toString(); }

    // ----------------------------------------------------------- generation

    private void startGeneration() {
        if (busy) return;
        String prompt, defaultTitle;
        Supplier<String> fallback = null;
        int tokens;
        switch (kind) {
            case LESSON -> {
                if (t("Subject").isEmpty() || t("Lesson title").isEmpty() || t("Grade / level").isEmpty()) { need("Subject, Grade / level, Lesson title"); return; }
                Map<String, String> v = new LinkedHashMap<>();
                v.put("subject", t("Subject")); v.put("grade", t("Grade / level")); v.put("topic", t("Lesson title"));
                v.put("reference", t("Reference")); v.put("materials", t("Materials")); v.put("concept", t("Concept"));
                v.put("objectives", t("Learning objectives")); v.put("format", c("Lesson format"));
                v.put("evaluation", t("Evaluation activity")); v.put("assignment", t("Assignment")); v.put("extra", t("Additional requirements"));
                meta = new String[]{t("Subject"), t("Grade / level"), t("Lesson title")};
                runSteps(DocBuilders.lessonSteps(v), "Lesson Plan - " + t("Lesson title"));
                return;
            }
            case SYLLABUS -> {
                if (t("Course title").isEmpty() || t("Course code").isEmpty()) { need("Course code, Course title"); return; }
                Map<String, String> v = new LinkedHashMap<>();
                v.put("code", t("Course code")); v.put("title", t("Course title")); v.put("credits", t("Credits"));
                v.put("desc", t("Course description")); v.put("sdg", t("SDG focus")); v.put("hours", t("Contact hours / week"));
                v.put("days", selectedDays()); v.put("time", t("Time")); v.put("consult", t("Consultation hours")); v.put("prereq", t("Pre-requisite"));
                v.put("outcomes", t("Course outcomes and indicators")); v.put("units", t("Units and examinations"));
                v.put("references", t("References")); v.put("extra", t("Additional requirements"));
                Map<String, String> profile = SyllabusProfileDialog.load(shell.settings(), shell.user().id());
                meta = new String[]{t("Course title"), t("Course code"), t("Course title")};
                runSteps(DocBuilders.syllabusSteps(v, profile, detailCheck == null || detailCheck.isSelected()), "Syllabus - " + t("Course title"));
                return;
            }
            default -> {
                if (t("Subject").isEmpty() || t("Topic").isEmpty() || t("Grade / year").isEmpty()) { need("Subject, Topic, Grade / year"); return; }
                List<String> types = new ArrayList<>();
                for (JCheckBox b : checks) if (b.isSelected()) types.add(b.getText());
                if (types.isEmpty()) { need("at least one Question type"); return; }
                prompt = ai.assessmentPrompt(t("Subject"), t("Topic"), t("Grade / year"), String.join(", ", types), c("Difficulty"), t("Number of items"), t("Additional requirements"));
                meta = new String[]{t("Subject"), t("Grade / year"), t("Topic")};
                defaultTitle = "Assessment - " + t("Topic");
                tokens = 2200;
            }
        }
        final String p = prompt;
        final int maxTokens = tokens;
        final Supplier<String> fb = fallback;
        currentId = null;
        updateDeleteBtn();
        metaLabel.setText("Unsaved draft");
        titleField.setText(defaultTitle);
        editor.setText("");
        stop.set(false);
        genStart = System.currentTimeMillis();
        savedTitle = null;
        savedContent = null;
        setBusy(true);
        statusLabel.setForeground(Theme.MUTED);
        statusLabel.setText("Starting\u2026 the first words can take a little while");

        new SwingWorker<Void, String>() {
            Exception error;
            @Override protected Void doInBackground() {
                try { ai.generate(p, maxTokens, chunk -> publish(chunk), stop::get); }
                catch (Exception e) { error = e; }
                return null;
            }
            @Override protected void process(List<String> chunks) {
                for (String s : chunks) editor.append(s);
                editor.setCaretPosition(editor.getDocument().getLength());
                int words = editor.getText().trim().split("\\s+").length;
                statusLabel.setText("Writing\u2026 " + words + " words");
            }
            @Override protected void done() { finish(error, fb); }
        }.execute();
    }

    /** Writes a lesson plan or syllabus section by section: fixed parts are typed by the app, the AI fills in small pieces. */
    private void runSteps(List<DocBuilders.Step> steps, String defaultTitle) {
        currentId = null;
        updateDeleteBtn();
        metaLabel.setText("Unsaved draft");
        titleField.setText(defaultTitle);
        editor.setText("");
        stop.set(false);
        genStart = System.currentTimeMillis();
        savedTitle = null;
        savedContent = null;
        setBusy(true);
        statusLabel.setForeground(Theme.MUTED);
        statusLabel.setText("Starting\u2026 the first part can take a little while");
        final int total = steps.size();

        new SwingWorker<Void, String>() {
            Exception error;
            int aiDone = 0;
            boolean aiDown = false;
            int stepStart = 0;

            @Override protected Void doInBackground() {
                for (int i = 0; i < total; i++) {
                    if (stop.get()) break;
                    DocBuilders.Step st = steps.get(i);
                    if (!st.label().isEmpty()) publish("\u0001P" + (i + 1) + "/" + total + "  " + st.label());
                    if (!st.before().isEmpty()) publish(st.before());
                    if (st.prompt() != null) {
                        if (aiDown) {
                            publish(st.placeholder());
                        } else {
                            publish("\u0001S");
                            try { ai.generate(st.prompt(), st.maxTokens(), chunk -> publish(chunk), stop::get); aiDone++; }
                            catch (Exception e) { error = e; aiDown = true; }
                            publish("\u0001E" + i);
                        }
                    }
                    if (!st.after().isEmpty()) publish(st.after());
                }
                return null;
            }

            @Override protected void process(List<String> chunks) {
                for (String s : chunks) {
                    if (s.startsWith("\u0001S")) {
                        stepStart = editor.getDocument().getLength();
                    } else if (s.startsWith("\u0001E")) {
                        try {
                            DocBuilders.Step st = steps.get(Integer.parseInt(s.substring(2)));
                            int len = editor.getDocument().getLength() - stepStart;
                            String raw = editor.getDocument().getText(stepStart, len);
                            editor.replaceRange(raw.isBlank() ? st.placeholder() : st.format().apply(raw), stepStart, stepStart + len);
                        } catch (Exception ignored) { }
                    } else if (s.startsWith("\u0001P")) {
                        statusLabel.setForeground(Theme.MUTED);
                        statusLabel.setText("Writing part " + s.substring(2));
                    } else {
                        editor.append(s);
                    }
                }
                editor.setCaretPosition(editor.getDocument().getLength());
            }

            @Override protected void done() { finishSteps(error, aiDone); }
        }.execute();
    }

    private void finishSteps(Exception error, int aiDone) {
        setBusy(false);
        String outcome = "completed";
        String logStatus = AuditService.OK;
        String msg = error == null ? "" : error.getMessage() == null ? error.toString() : error.getMessage();
        if (stop.get()) {
            statusLabel.setForeground(Theme.MUTED);
            statusLabel.setText("Stopped \u2014 partial draft kept");
            outcome = "stopped by the user, partial draft kept";
            logStatus = AuditService.INFO;
        } else if (error != null && aiDone == 0) {
            statusLabel.setForeground(Theme.AMBER_FG);
            statusLabel.setText("AI unavailable \u2014 outline created; fill in the [bracketed] parts");
            outcome = "AI unavailable, outline with placeholders created (" + msg + ")";
            logStatus = AuditService.FAILED;
        } else if (error != null) {
            statusLabel.setForeground(Theme.AMBER_FG);
            statusLabel.setText("Connection interrupted \u2014 some [bracketed] parts need your input");
            outcome = "interrupted after " + aiDone + " AI parts (" + msg + ")";
            logStatus = AuditService.FAILED;
        }
        addDisclaimer();
        int words = editor.getText().trim().isEmpty() ? 0 : editor.getText().trim().split("\\s+").length;
        if (!stop.get() && error == null) {
            statusLabel.setForeground(Theme.GREEN_FG);
            statusLabel.setText("Draft ready \u00B7 " + words + " words \u2014 review, then save");
        }
        editor.setCaretPosition(0);
        SwingUtilities.invokeLater(() -> editor.scrollRectToVisible(new Rectangle(0, 0, 1, 1)));
        shell.audit().log(shell.user(), AuditService.TRANSACTION, "AI generation: " + kind.one.toLowerCase(), kind.type, null, titleField.getText().trim(),
                "model " + ai.getModel() + "; " + outcome + "; " + words + " words; " + Math.round((System.currentTimeMillis() - genStart) / 1000.0) + " s", logStatus);
    }

    /** Every generated document ends with the disclaimer (once). */
    private void addDisclaimer() {
        String text = editor.getText();
        if (text.isBlank() || Disclaimer.present(text)) return;
        editor.setText(text.stripTrailing() + "\n\n" + Disclaimer.forDocument() + "\n");
    }

    private void finish(Exception error, Supplier<String> fallback) {
        setBusy(false);
        String text = editor.getText();
        String outcome = "completed";
        String logStatus = AuditService.OK;
        if (error != null) {
            String msg = error.getMessage() == null ? error.toString() : error.getMessage();
            if (text.isBlank()) {
                if (fallback != null) {
                    editor.setText("[TEMPLATE MODE - AI unavailable: " + msg + "]\n\n" + fallback.get());
                    outcome = "AI unavailable, offline template used (" + msg + ")";
                    logStatus = AuditService.FAILED;
                    statusLabel.setForeground(Theme.AMBER_FG);
                    statusLabel.setText("AI unavailable \u2014 a template was used instead");
                } else {
                    statusLabel.setText("");
                    outcome = "failed (" + msg + ")";
                    logStatus = AuditService.FAILED;
                    JOptionPane.showMessageDialog(this, msg, "Could not generate", JOptionPane.ERROR_MESSAGE);
                }
            } else {
                statusLabel.setForeground(Theme.AMBER_FG);
                statusLabel.setText("Connection interrupted \u2014 partial draft kept");
                outcome = "interrupted, partial draft kept (" + msg + ")";
                logStatus = AuditService.FAILED;
            }
        } else if (stop.get()) {
            statusLabel.setText("Stopped \u2014 partial draft kept");
            outcome = "stopped by the user, partial draft kept";
            logStatus = AuditService.INFO;
        } else {
            editor.setText(GeneratorService.cleanText(text));
            addDisclaimer();
            int words = editor.getText().trim().isEmpty() ? 0 : editor.getText().trim().split("\\s+").length;
            statusLabel.setForeground(Theme.GREEN_FG);
            statusLabel.setText("Draft ready \u00B7 " + words + " words \u2014 review, then save");
        }
        editor.setCaretPosition(0);
        SwingUtilities.invokeLater(() -> editor.scrollRectToVisible(new Rectangle(0, 0, 1, 1)));
        String finalText = editor.getText().trim();
        int words = finalText.isEmpty() ? 0 : finalText.split("\\s+").length;
        shell.audit().log(shell.user(), AuditService.TRANSACTION, "AI generation: " + kind.one.toLowerCase(), kind.type, null, titleField.getText().trim(),
                "model " + ai.getModel() + "; " + outcome + "; " + words + " words; " + Math.round((System.currentTimeMillis() - genStart) / 1000.0) + " s", logStatus);
    }

    private void setBusy(boolean b) {
        busy = b;
        genBtn.setEnabled(!b);
        genBtn.setText(b ? "Generating\u2026" : kind.action);
        stopBtn.setVisible(b);
        saveBtn.setEnabled(!b);
        pdfBtn.setEnabled(!b);
        copyBtn.setEnabled(!b);
        deleteBtn.setEnabled(!b);
        editor.setEditable(!b);
    }

    private void need(String what) {
        JOptionPane.showMessageDialog(this, "Please fill in: " + what + ".", "Missing information", JOptionPane.INFORMATION_MESSAGE);
    }

    // ------------------------------------------------------ save / export

    private void save() {
        String content = editor.getText();
        String title = titleField.getText().trim();
        if (content.isBlank() || title.isBlank()) {
            JOptionPane.showMessageDialog(this, "Generate or type some content and a title first.");
            return;
        }
        if (meta == null) meta = new String[]{"", "", ""};
        try {
            boolean created = currentId == null;
            currentId = docs.save(shell.user().id(), currentId, kind.type, title, meta[0], meta[1], meta[2], content);
            int words = content.trim().split("\\s+").length;
            if (created) {
                shell.audit().log(shell.user(), AuditService.CREATE, kind.one + " created", kind.type, currentId, title,
                        "subject: " + meta[0] + "; level: " + meta[1] + "; " + words + " words");
            } else {
                shell.audit().log(shell.user(), AuditService.MODIFY, kind.one + " updated", kind.type, currentId, title, describeChange(title, content));
            }
            savedTitle = title;
            savedContent = content;
            metaLabel.setText("Saved \u00B7 #" + currentId);
            updateDeleteBtn();
            flash("Saved to your documents");
            shell.dataChanged();
        } catch (Exception ex) {
            error(ex);
        }
    }

    /** Logo image paths from the institution profile (syllabi only). */
    private String[] logos() {
        if (kind != Kind.SYLLABUS) return new String[]{null, null};
        Map<String, String> p = SyllabusProfileDialog.load(shell.settings(), shell.user().id());
        return new String[]{p.get("logo_left"), p.get("logo_right")};
    }

    private String describeChange(String title, String content) {
        List<String> parts = new ArrayList<>();
        if (savedTitle != null && !savedTitle.equals(title)) parts.add("title: '" + savedTitle + "' -> '" + title + "'");
        if (savedContent != null && !savedContent.equals(content))
            parts.add("content edited (" + savedContent.length() + " -> " + content.length() + " characters)");
        return parts.isEmpty() ? "saved without changes" : String.join("; ", parts);
    }

    private void exportPdf() {
        if (editor.getText().isBlank()) { JOptionPane.showMessageDialog(this, "There is no content to export."); return; }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new java.io.File(titleField.getText().replaceAll("[^a-zA-Z0-9-_ ]", "_") + ".pdf"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path path = fc.getSelectedFile().toPath();
        if (!path.toString().toLowerCase().endsWith(".pdf")) path = Path.of(path + ".pdf");
        try {
            String[] lg = logos();
            new PdfService().export(titleField.getText(), editor.getText(), path, lg[0], lg[1]);
            shell.audit().log(shell.user(), AuditService.TRANSACTION, "PDF export", kind.type, currentId, titleField.getText().trim(), "exported to " + path);
            flash("PDF exported");
            JOptionPane.showMessageDialog(this, "PDF exported to:\n" + path);
        } catch (Exception ex) {
            shell.audit().log(shell.user(), AuditService.TRANSACTION, "PDF export", kind.type, currentId, titleField.getText().trim(), "export failed: " + ex.getMessage(), AuditService.FAILED);
            error(ex);
        }
    }

    private void copy() {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(editor.getText()), null);
        flash("Copied to clipboard");
    }

    private void flash(String msg) {
        statusLabel.setForeground(Theme.GREEN_FG);
        statusLabel.setText(msg);
        if (flashTimer != null) flashTimer.stop();
        flashTimer = new javax.swing.Timer(4000, e -> statusLabel.setText(""));
        flashTimer.setRepeats(false);
        flashTimer.start();
    }

    private void error(Exception ex) {
        Throwable t = ex.getCause() != null ? ex.getCause() : ex;
        JOptionPane.showMessageDialog(this, t.getMessage() == null ? t.toString() : t.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    // -------------------------------------------------------------- library

    private JComponent buildLibrary() {
        UI.Card card = new UI.Card(new BorderLayout(0, 14));
        card.setBorder(new EmptyBorder(20, 22, 20, 22));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 3));
        titles.setOpaque(false);
        titles.add(UI.label("Saved " + kind.many.toLowerCase(), Font.BOLD, 18, Theme.INK));
        titles.add(UI.muted("Double-click a row to open it as a PDF \u00B7 select several rows to delete them together", 13));
        top.add(titles, BorderLayout.WEST);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        btns.add(libPdf); btns.add(libEdit); btns.add(libDel);
        top.add(btns, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        UI.table(table);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        card.add(UI.scroll(table), BorderLayout.CENTER);

        libPdf.addActionListener(e -> openPdfSelected());
        libEdit.addActionListener(e -> editSelected());
        libDel.addActionListener(e -> deleteSelected());

        JPopupMenu menu = new JPopupMenu();
        JMenuItem miPdf = new JMenuItem("Open as PDF");
        JMenuItem miEdit = new JMenuItem("Edit in editor");
        JMenuItem miDel = new JMenuItem("Delete");
        miPdf.addActionListener(e -> openPdfSelected());
        miEdit.addActionListener(e -> editSelected());
        miDel.addActionListener(e -> deleteSelected());
        menu.add(miPdf); menu.add(miEdit); menu.addSeparator(); menu.add(miDel);

        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) openPdfSelected();
            }
            @Override public void mousePressed(MouseEvent e) { popup(e); }
            @Override public void mouseReleased(MouseEvent e) { popup(e); }
            private void popup(MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                int row = table.rowAtPoint(e.getPoint());
                if (row >= 0 && !table.isRowSelected(row)) table.setRowSelectionInterval(row, row);
                if (row >= 0) menu.show(table, e.getX(), e.getY());
            }
        });
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("DELETE"), "deleteDocs");
        table.getActionMap().put("deleteDocs", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { deleteSelected(); }
        });
        return card;
    }

    @Override public void refresh() {
        libraryDocs.clear();
        DefaultTableModel m = new DefaultTableModel(new Object[]{"Title", "Subject", "Level", "Created"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        try {
            DateTimeFormatter f = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
            for (DocumentService.Document d : docs.list(shell.user().id())) {
                if (!d.type().equals(kind.type)) continue;
                libraryDocs.add(d);
                m.addRow(new Object[]{d.title(), d.subject() == null ? "" : d.subject(), d.gradeLevel() == null ? "" : d.gradeLevel(),
                        DashboardPage.dateOf(d.createdAt()).format(f)});
            }
        } catch (Exception ex) {
            error(ex);
        }
        table.setModel(m);
        if (table.getColumnModel().getColumnCount() == 4) {
            table.getColumnModel().getColumn(0).setPreferredWidth(380);
            table.getColumnModel().getColumn(1).setPreferredWidth(190);
            table.getColumnModel().getColumn(2).setPreferredWidth(130);
            table.getColumnModel().getColumn(3).setMinWidth(130);
            table.getColumnModel().getColumn(3).setMaxWidth(150);
        }
    }

    private void showLibrary(boolean on) {
        showingLibrary = on;
        if (on) refresh();
        views.show(viewHost, on ? "lib" : "work");
        toggleBtn.setText(on ? "Back to editor" : "Saved " + kind.many.toLowerCase());
        toggleBtn.setIconName(on ? "lesson" : "folder");
    }

    /** Documents behind the selected table rows. */
    private List<DocumentService.Document> selectedDocs() {
        List<DocumentService.Document> out = new ArrayList<>();
        for (int row : table.getSelectedRows()) {
            int idx = table.convertRowIndexToModel(row);
            if (idx >= 0 && idx < libraryDocs.size()) out.add(libraryDocs.get(idx));
        }
        return out;
    }

    private void editSelected() {
        List<DocumentService.Document> sel = selectedDocs();
        if (sel.size() != 1) { JOptionPane.showMessageDialog(this, "Select one document to edit."); return; }
        load(sel.get(0));
    }

    private void openPdfSelected() {
        List<DocumentService.Document> sel = selectedDocs();
        if (sel.size() != 1) { JOptionPane.showMessageDialog(this, "Select one document to open as a PDF."); return; }
        openAsPdf(sel.get(0));
    }

    /** Builds a PDF of the saved document in a temporary folder and opens it with the computer's PDF viewer. */
    private void openAsPdf(DocumentService.Document d) {
        try {
            Path dir = Path.of(System.getProperty("java.io.tmpdir"), "TeacherAssistantAI");
            Files.createDirectories(dir);
            String base = d.title().replaceAll("[^a-zA-Z0-9-_ ]", "_").trim();
            if (base.isEmpty()) base = "document";
            Path file = dir.resolve(base + "_" + d.id() + ".pdf");
            PdfService pdf = new PdfService();
            try {
                String[] lg = logos();
                pdf.export(d.title(), d.content(), file, lg[0], lg[1]);
            } catch (java.io.IOException locked) {
                // an older copy may still be open in the viewer: write a fresh file instead
                file = dir.resolve(base + "_" + d.id() + "_" + System.currentTimeMillis() + ".pdf");
                String[] lg2 = logos();
                pdf.export(d.title(), d.content(), file, lg2[0], lg2[1]);
            }
            file.toFile().deleteOnExit();
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                JOptionPane.showMessageDialog(this, "Opening files is not supported here. The PDF was saved at:\n" + file);
                return;
            }
            try {
                Desktop.getDesktop().open(file.toFile());
            } catch (Exception noViewer) {
                JOptionPane.showMessageDialog(this, "No PDF viewer is set up on this computer.\nThe PDF was saved at:\n" + file, "Cannot open PDF", JOptionPane.INFORMATION_MESSAGE);
            }
            shell.audit().log(shell.user(), AuditService.TRANSACTION, "PDF opened", kind.type, d.id(), d.title(), "opened as PDF from the saved list");
        } catch (Exception ex) {
            shell.audit().log(shell.user(), AuditService.TRANSACTION, "PDF opened", kind.type, d.id(), d.title(), "failed: " + ex.getMessage(), AuditService.FAILED);
            error(ex);
        }
    }

    private void deleteSelected() {
        List<DocumentService.Document> sel = selectedDocs();
        if (sel.isEmpty()) { JOptionPane.showMessageDialog(this, "Select a document first."); return; }
        String msg;
        if (sel.size() == 1) {
            msg = "Delete \u201C" + sel.get(0).title() + "\u201D permanently?";
        } else {
            StringBuilder sb = new StringBuilder("Delete these " + sel.size() + " documents permanently?\n");
            for (int i = 0; i < Math.min(5, sel.size()); i++) sb.append("\n\u2022 ").append(sel.get(i).title());
            if (sel.size() > 5) sb.append("\n\u2026 and ").append(sel.size() - 5).append(" more");
            msg = sb.toString();
        }
        if (JOptionPane.showConfirmDialog(this, msg + "\n\nThis cannot be undone.", "Confirm delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        try {
            List<Integer> ids = new ArrayList<>();
            for (DocumentService.Document d : sel) ids.add(d.id());
            docs.deleteMany(shell.user().id(), ids);
            for (DocumentService.Document d : sel) {
                shell.audit().log(shell.user(), AuditService.DELETE, kind.one + " deleted", kind.type, d.id(), d.title(),
                        "subject: " + (d.subject() == null ? "" : d.subject()) + "; level: " + (d.gradeLevel() == null ? "" : d.gradeLevel()));
                if (currentId != null && currentId == d.id()) detachCurrent();
            }
            shell.dataChanged();
        } catch (Exception ex) {
            error(ex);
        }
    }

    /** Delete button in the editor: removes the saved copy but keeps the text on screen as an unsaved draft. */
    private void deleteCurrent() {
        if (currentId == null) return;
        String title = titleField.getText().trim();
        if (JOptionPane.showConfirmDialog(this, "Delete the saved copy of \u201C" + title + "\u201D permanently?\nThe text stays in the editor as an unsaved draft.\n\nThis cannot be undone.",
                "Confirm delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        try {
            int id = currentId;
            docs.delete(shell.user().id(), id);
            shell.audit().log(shell.user(), AuditService.DELETE, kind.one + " deleted", kind.type, id, title,
                    "subject: " + (meta == null ? "" : meta[0]) + "; level: " + (meta == null ? "" : meta[1]) + "; deleted from the editor");
            detachCurrent();
            flash("Deleted from saved documents");
            shell.dataChanged();
        } catch (Exception ex) {
            error(ex);
        }
    }

    /** The open document no longer exists in the database: treat the editor text as a new draft. */
    private void detachCurrent() {
        currentId = null;
        savedTitle = null;
        savedContent = null;
        metaLabel.setText("Unsaved draft");
        updateDeleteBtn();
    }

    private void updateDeleteBtn() { deleteBtn.setVisible(currentId != null); }

    /** Loads a saved document into the editor. */
    void load(DocumentService.Document d) {
        currentId = d.id();
        savedTitle = d.title();
        savedContent = d.content();
        updateDeleteBtn();
        meta = new String[]{d.subject() == null ? "" : d.subject(), d.gradeLevel() == null ? "" : d.gradeLevel(), d.topic() == null ? "" : d.topic()};
        titleField.setText(d.title());
        editor.setText(d.content());
        editor.setCaretPosition(0);
        SwingUtilities.invokeLater(() -> editor.scrollRectToVisible(new Rectangle(0, 0, 1, 1)));
        metaLabel.setText("Saved \u00B7 #" + d.id());
        statusLabel.setForeground(Theme.MUTED);
        statusLabel.setText("Loaded. Saving will update this document.");
        showLibrary(false);
    }
}
