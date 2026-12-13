package com.teacherassistant;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

public class LoginFrame extends JFrame {
    private final AuthService auth = new AuthService();
    private final UI.Field name = new UI.Field("");
    private final UI.Field email = new UI.Field("");
    private final UI.PField password = new UI.PField();
    private final JLabel message = UI.label(" ", Font.PLAIN, 13, Theme.RED_FG);
    private final JLabel title = UI.label("Welcome back", Font.PLAIN, 28, Theme.INK);
    private final JLabel sub = UI.muted("Sign in to your teaching workspace.", 14);
    private final UI.Btn submit = new UI.Btn("Sign in", null, UI.Btn.Style.PRIMARY);
    private final UI.Btn toggle = new UI.Btn("New here? Create an account", null, UI.Btn.Style.GHOST);
    private final JPanel nameGroup = UI.group("Full name", name);
    private final AuditService audit = new AuditService();
    private boolean registerMode = false;

    public LoginFrame() {
        setTitle("Teacher Assistant AI | Sign in");
        setIconImage(UI.appIcon());
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 640);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
        setExtendedState(JFrame.MAXIMIZED_BOTH);   // always start maximized

        JPanel root = new JPanel(new BorderLayout());
        setContentPane(root);
        root.add(brandPanel(), BorderLayout.WEST);
        root.add(formPanel(), BorderLayout.CENTER);

        submit.addActionListener(e -> submit());
        toggle.addActionListener(e -> setMode(!registerMode));
        for (JTextField f : new JTextField[]{name, email, password}) f.addActionListener(e -> submit());
        setMode(false);
    }

    private JComponent brandPanel() {
        JPanel p = new JPanel();
        p.setBackground(Theme.NAVY);
        p.setPreferredSize(new Dimension(440, 0));
        p.setBorder(new EmptyBorder(48, 44, 40, 44));
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));

        JPanel logoRow = new JPanel(new BorderLayout(12, 0));
        logoRow.setOpaque(false);
        logoRow.setAlignmentX(LEFT_ALIGNMENT);
        JLabel logo = new JLabel(Icons.get("cap", 24, Color.WHITE)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                UI.aa(g2);
                g2.setColor(Theme.NAVY_ACTIVE);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 16, 16));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        logo.setHorizontalAlignment(SwingConstants.CENTER);
        logo.setPreferredSize(new Dimension(44, 44));
        JPanel names = new JPanel(new GridLayout(2, 1));
        names.setOpaque(false);
        names.add(UI.label("Teacher Assistant", Font.BOLD, 17, Color.WHITE));
        names.add(UI.label("AI-BASED WORKSPACE", Font.PLAIN, 10, Theme.NAV_MUTED));
        logoRow.add(logo, BorderLayout.WEST);
        logoRow.add(names, BorderLayout.CENTER);
        logoRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        p.add(logoRow);

        p.add(Box.createVerticalStrut(80));
        JLabel h = UI.label("<html>Plan lessons and<br>syllabi in minutes,<br>not hours.</html>", Font.PLAIN, 30, Color.WHITE);
        h.setAlignmentX(LEFT_ALIGNMENT);
        p.add(h);
        p.add(Box.createVerticalStrut(16));
        JLabel s = UI.label("<html>Draft with your own local AI model,<br>then edit and keep everything on<br>your computer.</html>", Font.PLAIN, 14, Theme.NAV_TEXT);
        s.setAlignmentX(LEFT_ALIGNMENT);
        p.add(s);
        p.add(Box.createVerticalStrut(32));
        for (String f : new String[]{"Lesson plans, syllabi, and assessments", "Works offline with Ollama", "Export to PDF in one click"}) {
            JLabel l = UI.label(f, Font.PLAIN, 14, Color.WHITE);
            l.setIcon(Icons.get("check", 18, new Color(0x7F, 0xD1, 0xA3)));
            l.setIconTextGap(10);
            l.setAlignmentX(LEFT_ALIGNMENT);
            p.add(l);
            p.add(Box.createVerticalStrut(12));
        }
        p.add(Box.createVerticalGlue());
        return p;
    }

    private JComponent formPanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(Theme.BG);
        UI.Card card = new UI.Card(new BorderLayout()) {
            @Override public Dimension getPreferredSize() { Dimension d = super.getPreferredSize(); d.width = 410; return d; }
        };
        card.setBorder(new EmptyBorder(34, 36, 30, 36));

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        title.setAlignmentX(LEFT_ALIGNMENT);
        sub.setAlignmentX(LEFT_ALIGNMENT);
        col.add(title);
        col.add(Box.createVerticalStrut(6));
        col.add(sub);
        col.add(Box.createVerticalStrut(24));
        col.add(nameGroup);
        col.add(Box.createVerticalStrut(14));
        col.add(UI.group("Email", email));
        col.add(Box.createVerticalStrut(14));
        col.add(UI.group("Password", password));
        col.add(Box.createVerticalStrut(10));
        message.setAlignmentX(LEFT_ALIGNMENT);
        col.add(message);
        col.add(Box.createVerticalStrut(10));
        JPanel sw = new UI.Row(new BorderLayout());
        sw.add(submit, BorderLayout.CENTER);
        col.add(sw);
        col.add(Box.createVerticalStrut(10));
        JPanel tw = new UI.Row(new BorderLayout());
        tw.add(toggle, BorderLayout.CENTER);
        col.add(tw);
        col.add(Box.createVerticalStrut(14));
        JLabel note = UI.muted("<html><body style='width:330px'>AI-generated content must be reviewed and verified by the teacher before use.</body></html>", 11);
        note.setAlignmentX(LEFT_ALIGNMENT);
        col.add(note);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(col, BorderLayout.NORTH);
        card.add(top, BorderLayout.CENTER);
        p.add(card, new GridBagConstraints(0, 0, 1, 1, 0, 0, GridBagConstraints.CENTER, GridBagConstraints.NONE, new Insets(20, 0, 20, 0), 0, 0));
        return p;
    }

    private void setMode(boolean register) {
        registerMode = register;
        nameGroup.setVisible(register);
        title.setText(register ? "Create your account" : "Welcome back");
        sub.setText(register ? "Set up a local teacher account." : "Sign in to your teaching workspace.");
        submit.setText(register ? "Create account" : "Sign in");
        toggle.setText(register ? "Already have an account? Sign in" : "New here? Create an account");
        message.setText(" ");
        message.setForeground(Theme.RED_FG);
        password.setText("");
        revalidate();
        repaint();
    }

    private void submit() {
        message.setForeground(Theme.RED_FG);
        message.setText(" ");
        try {
            if (registerMode) {
                auth.register(name.getText(), email.getText(), password.getPassword());
                String mail = email.getText();
                Integer newId = audit.userIdByEmail(mail);
                audit.log(newId, name.getText().trim(), AuditService.ADMIN, "Account created", "USER", newId, mail.trim().toLowerCase(), "New teacher account registered", AuditService.OK);
                setMode(false);
                email.setText(mail);
                message.setForeground(Theme.GREEN_FG);
                message.setText("Account created. You can now sign in.");
            } else {
                setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
                AuthService.User u = auth.login(email.getText(), password.getPassword());
                if (u == null) {
                    message.setText("Incorrect email or password.");
                    audit.log(audit.userIdByEmail(email.getText()), email.getText().trim(), AuditService.ADMIN, "Failed sign-in", "USER", null,
                            email.getText().trim().toLowerCase(), "Incorrect email or password", AuditService.FAILED);
                    return;
                }
                audit.log(u, AuditService.ADMIN, "Login", "USER", u.id(), u.email(), "Signed in");
                new DashboardFrame(u).setVisible(true);
                dispose();
            }
        } catch (Exception ex) {
            message.setText(ex.getMessage() == null ? "Something went wrong." : ex.getMessage());
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }
}
