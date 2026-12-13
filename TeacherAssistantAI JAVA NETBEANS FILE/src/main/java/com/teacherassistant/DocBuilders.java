package com.teacherassistant;

import java.util.*;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds a lesson plan or syllabus in the teacher's own format. The fixed parts (headings, tables, policies...) are
 * written by the app; the AI only writes small pieces (a question, a list, a learning-plan row). This keeps the format
 * exact and gives much better results from a small local model.
 */
final class DocBuilders {
    private DocBuilders() {}

    /**
     * One piece of the document. {@code before} is written first; when {@code prompt} is not null the AI answer is
     * streamed after it and then turned into its final form by {@code format}; {@code after} is written last.
     */
    record Step(String label, String before, String prompt, int maxTokens, UnaryOperator<String> format, String placeholder, String after) {}

    static Step text(String t) { return new Step("", t, null, 0, null, null, ""); }

    static Step ai(String label, String before, String prompt, int tokens, UnaryOperator<String> fmt, String placeholder, String after) {
        return new Step(label, before, prompt, tokens, fmt, placeholder, after);
    }

    /** Test helper: builds the whole document with a stand-in for the AI. */
    static String assemble(List<Step> steps, Function<String, String> fakeAi) {
        StringBuilder sb = new StringBuilder();
        for (Step s : steps) {
            sb.append(s.before());
            if (s.prompt() != null) sb.append(s.format().apply(fakeAi.apply(s.prompt())));
            sb.append(s.after());
        }
        return sb.toString();
    }

    // ================================================================ text helpers

    /** Lines of an AI answer without list markers, intro sentences, or blanks. */
    static List<String> items(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        for (String l : GeneratorService.cleanText(raw).split("\n")) {
            String t = l.strip();
            if (t.isEmpty()) continue;
            t = t.replaceFirst("^(?:[\u2022\u2013\\-*+]|\\(?\\d{1,2}[.)]|\\(?[a-zA-Z][.)])\\s+", "").strip();
            if (t.isEmpty()) continue;
            if (t.endsWith(":") && t.length() < 90) continue;                       // "Here are the questions:"
            if (t.matches("(?i)^(sure|here (are|is)|certainly|okay)\\b.*") && t.length() < 90) continue;
            out.add(t);
        }
        return out;
    }

    static String oneLine(String raw) {
        String s = String.join(" ", items(raw)).strip();
        if (s.length() > 1 && (s.startsWith("\"") || s.startsWith("\u201C")) && (s.endsWith("\"") || s.endsWith("\u201D")))
            s = s.substring(1, s.length() - 1).strip();
        return s;
    }

    static String bullets(String raw, int max) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String t : items(raw)) {
            if (n++ == max) break;
            sb.append("\u2022 ").append(t).append('\n');
        }
        return sb.toString();
    }

    static String bulletsOrNone(String raw, int max, String placeholder) {
        String b = bullets(raw, max);
        return b.isEmpty() ? "\u2022 " + placeholder + "\n" : b;
    }

    /** Reads "LABEL: text" answers. Lines that follow a label are added to it. */
    static Map<String, String> labeled(String raw, String... labels) {
        Map<String, String> out = new LinkedHashMap<>();
        if (raw == null) return out;
        List<Pattern> pats = new ArrayList<>();
        for (String l : labels) pats.add(Pattern.compile("^\\W*" + Pattern.quote(l) + "\\s*[:\\-\u2013]\\s*(.*)$", Pattern.CASE_INSENSITIVE));
        String cur = null;
        for (String line : GeneratorService.cleanText(raw).split("\n")) {
            String t = line.strip();
            if (t.isEmpty()) continue;
            boolean hit = false;
            for (int i = 0; i < labels.length; i++) {
                Matcher m = pats.get(i).matcher(t);
                if (m.matches()) { cur = labels[i]; out.put(cur, m.group(1).strip()); hit = true; break; }
            }
            if (!hit && cur != null) {
                String item = t.replaceFirst("^(?:[\u2022\u2013\\-*+])\\s+", "");
                out.merge(cur, "; " + item, (a, b) -> a.isEmpty() ? item : a + b);
            }
        }
        return out;
    }

    static List<String> split(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String p : s.split("[;\n]")) { String t = p.strip(); if (!t.isEmpty()) out.add(t); }
        return out;
    }

    /** One table cell: single line, no pipes; line breaks are written as " // ". */
    static String cell(String s) {
        if (s == null) return "";
        return s.replace("\r", "").replace("|", "/").replaceAll("\\s*\n\\s*", " // ").strip();
    }

    static String join(List<String> parts) { return String.join(" // ", parts); }

    static String letter(List<String> parts) {
        List<String> o = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) o.add((char) ('a' + i) + ". " + parts.get(i));
        return join(o);
    }

    static String nz(String s) { return s == null ? "" : s.strip(); }

    /** User text, one point per line, as bullets (existing bullets/numbers are removed first). */
    static String userBullets(String text) {
        StringBuilder sb = new StringBuilder();
        for (String t : items(text)) sb.append("\u2022 ").append(t).append('\n');
        return sb.toString();
    }

    // ---- questions with answers ------------------------------------------------

    private static final Pattern Q_LINE = Pattern.compile("^\\W*(?:Q|Question)\\s*\\d*\\s*[:.)\\-\u2013]\\s*(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern A_LINE = Pattern.compile("^\\W*(?:A|Answer|Possible answer)\\s*[:\\-\u2013]\\s*(.*)$", Pattern.CASE_INSENSITIVE);

    /** Reads "Q: ... / A: ..." pairs from an AI answer. Returns {question, answer} (answer may be empty). */
    static List<String[]> parseQa(String raw) {
        List<String[]> out = new ArrayList<>();
        if (raw == null) return out;
        String[] cur = null;
        boolean inAnswer = false;
        for (String l : GeneratorService.cleanText(raw).split("\n")) {
            String t = l.strip();
            if (t.isEmpty()) continue;
            Matcher a = A_LINE.matcher(t), q = Q_LINE.matcher(t);
            if (a.matches() && cur != null) { cur[1] = a.group(1).strip(); inAnswer = true; }
            else if (q.matches()) { cur = new String[]{q.group(1).strip(), ""}; out.add(cur); inAnswer = false; }
            else if (cur != null && inAnswer && !t.endsWith("?")) { cur[1] = (cur[1] + " " + t).strip(); }
            else if (cur != null && !cur[0].isEmpty() && cur[1].isEmpty() && !t.endsWith("?")) { cur[0] = cur[0] + " " + t; }
            else if (!t.endsWith(":")) { cur = new String[]{t.replaceFirst("^(?:[\u2022\u2013\\-*+]|\\(?\\d{1,2}[.)])\\s+", ""), ""}; out.add(cur); inAnswer = false; }
        }
        return out;
    }

    /** Bulleted questions, each followed by its answer on the next line. */
    static String questionsWithAnswers(String raw, int max, String placeholder) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String[] qa : parseQa(raw)) {
            if (qa[0].isEmpty()) continue;
            if (n++ == max) break;
            sb.append("\u2022 ").append(qa[0]).append('\n');
            sb.append("   Answer: ").append(qa[1].isEmpty() ? "[teacher to supply the answer]" : qa[1]).append('\n');
        }
        return n == 0 ? "\u2022 " + placeholder + "\n" : sb.toString();
    }

    /** One question followed by a possible answer. */
    static String questionWithAnswer(String raw, String answerLabel) {
        List<String[]> l = parseQa(raw);
        if (l.isEmpty()) return oneLine(raw) + "\n" + answerLabel + ": [teacher to supply the answer]\n\n";
        String[] qa = l.get(0);
        return qa[0] + "\n" + answerLabel + ": " + (qa[1].isEmpty() ? "[teacher to supply the answer]" : qa[1]) + "\n\n";
    }

    /** "Term - definition" lines; a line with no definition is marked for the teacher. */
    static String definitions(String raw, int max, String placeholder) {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String t : items(raw)) {
            if (n++ == max) break;
            String[] p = t.split("\\s+[\\-\u2013\u2014:]\\s+", 2);
            if (p.length < 2) p = t.split(":\\s+", 2);
            sb.append("\u2022 ").append(p[0].strip().replaceAll("[\"\u201C\u201D]", ""));
            sb.append(p.length == 2 ? " - " + p[1].strip() : " - [add the definition]").append('\n');
        }
        return n == 0 ? "\u2022 " + placeholder + "\n" : sb.toString();
    }

    private static final String QA_FORMAT = " Use EXACTLY this format for every item, two lines each:\nQ: the question\nA: the correct answer in 1-2 complete sentences.\n"
            + "Do not add numbering or any introduction.";

    // ================================================================ lesson plan

    /** Keys: subject, grade, topic, reference, materials, concept, objectives, format, evaluation, assignment, extra. */
    static List<Step> lessonSteps(Map<String, String> v) {
        String subject = nz(v.get("subject")), grade = nz(v.get("grade")), topic = nz(v.get("topic"));
        String ref = nz(v.get("reference")), materials = nz(v.get("materials")), concept = nz(v.get("concept"));
        String objectives = nz(v.get("objectives")), evaluation = nz(v.get("evaluation")), assignment = nz(v.get("assignment"));
        String extra = nz(v.get("extra"));
        boolean reading = nz(v.get("format")).toLowerCase().startsWith("reading");

        String base = "You are an experienced Filipino teacher writing a lesson plan. Subject: " + subject + ". Grade level: " + grade
                + ". Lesson title: " + topic + "."
                + (ref.isEmpty() ? "" : " Reference: " + ref + ".")
                + (concept.isEmpty() ? "" : " Concept: " + concept + ".")
                + (extra.isEmpty() ? "" : " Additional requirements: " + extra + ".")
                + " Use plain text only (no markdown, no asterisks). ";

        List<Step> s = new ArrayList<>();
        s.add(text("LESSON PLAN\n\nI. OBJECTIVES\nAt the end of this lesson, the students should be able to:\n"));
        if (objectives.isEmpty()) {
            s.add(ai("Objectives", "", base + "Write exactly 3 learning objectives for this lesson. Each starts with a verb in lower case (explain, relate, perform...), one per line, no numbering and no introduction.",
                    130, raw -> bulletsOrNone(raw, 4, "(write the objectives)") + "\n", "\u2022 [Write the lesson objectives]\n\n", ""));
        } else {
            s.add(text(userBullets(objectives) + "\n"));
        }

        s.add(text("II. SUBJECT MATTER\nTitle: " + topic + "\n"
                + "Reference: " + (ref.isEmpty() ? "[add the reference]" : ref) + "\n"
                + "Materials: " + (materials.isEmpty() ? "Copies of the lesson material, lesson plan" : materials) + "\n"));
        if (concept.isEmpty()) {
            s.add(ai("Concept", "Concept: ", base + "Write the concept of the lesson in 2 sentences, starting with \"In this lesson we will\". Output only the sentences.",
                    110, raw -> oneLine(raw) + "\n\n", "[Write the concept of the lesson]\n\n", ""));
        } else {
            s.add(text("Concept: " + concept + "\n\n"));
        }

        s.add(text("Key Terms and Definitions\n"));
        s.add(ai("Key terms", "", base + "List exactly 4 important terms or concepts that a learner must understand to master this lesson, each with a clear, simple definition. One per line in this format: Term - definition. Output only the 4 lines.",
                220, raw -> definitions(raw, 5, "(add key terms and their definitions)") + "\n", "\u2022 [Add the key terms with their definitions]\n\n", ""));

        s.add(text("III. PROCEDURE\n\n1. Motivation\n"));
        s.add(ai("Motivation", "", base + "Write ONE motivation question (a single sentence) that gets learners thinking about their own life or experience before the lesson, and a sample answer a learner might give." + QA_FORMAT,
                130, raw -> questionWithAnswer(raw, "Possible answer"), "[Write the motivation question]\nPossible answer: [sample answer]\n\n", ""));
        s.add(text("2. Motive Question\n"));
        s.add(ai("Motive question", "", base + "Write ONE motive question (a single sentence) that gives learners a purpose for studying this lesson, and its answer." + QA_FORMAT,
                130, raw -> questionWithAnswer(raw, "Answer"), "[Write the motive question]\nAnswer: [answer]\n\n", ""));
        s.add(text("3. Unlocking of Difficulties\nPair with a classmate and think of one word from the five vocabulary words that you can relate to real life.\n"));
        s.add(ai("Vocabulary", "", base + "List exactly 5 key or difficult words that learners will meet in this lesson, each with a short, simple definition. One per line in this format: Word - definition. Every line MUST have a definition. Output only the 5 lines.",
                220, raw -> definitions(raw, 5, "(add vocabulary words)") + "\n", "\u2022 [Add five vocabulary words with their meanings]\n\n", ""));

        if (reading) {
            s.add(text("4. Pre-Reading\nPresent the title of the lesson, \"" + topic + "\", and ask the students to predict its possible message.\n"));
            s.add(ai("Pre-reading questions", "", base + "Write exactly 5 pre-reading questions for learners. Cover predictions, background knowledge, and feelings. Give a sample answer for each." + QA_FORMAT,
                    450, raw -> questionsWithAnswers(raw, 6, "(add pre-reading questions)") + "\n", "\u2022 [Write the pre-reading questions]\n\n", ""));
            s.add(text("5. During-Reading\n"));
            s.add(ai("During-reading", "", base + "Write exactly 3 short teacher directions for the during-reading activity (for example reading aloud, underlining, noting). One per line, no numbering. Output only the directions.",
                    130, raw -> bulletsOrNone(raw, 3, "(add during-reading directions)") + "\n", "\u2022 [Write the during-reading directions]\n\n", ""));
            s.add(text("6. Post-Reading\n"));
            s.add(ai("Post-reading questions", "", base + "Write exactly 5 post-reading discussion questions about the meaning and message of the lesson, each with its answer." + QA_FORMAT,
                    450, raw -> questionsWithAnswers(raw, 5, "(add post-reading questions)") + "\n", "\u2022 [Write the post-reading questions]\n\n", ""));
        } else {
            s.add(text("4. Presentation of the Lesson\n"));
            s.add(ai("Presentation", "", base + "Write 5 short steps the teacher follows to present and explain the lesson, one per line, no numbering. Output only the steps.",
                    240, raw -> bulletsOrNone(raw, 6, "(add the presentation steps)") + "\n", "\u2022 [Write the presentation steps]\n\n", ""));
            s.add(text("5. Discussion\n"));
            s.add(ai("Discussion questions", "", base + "Write exactly 5 discussion questions that check understanding of the lesson, each with its correct answer." + QA_FORMAT,
                    450, raw -> questionsWithAnswers(raw, 5, "(add discussion questions)") + "\n", "\u2022 [Write the discussion questions]\n\n", ""));
            s.add(text("6. Application\n"));
            s.add(ai("Application", "", base + "Describe one short application activity where learners use what they learned, in 3 short steps, one per line, no numbering. Output only the steps.",
                    170, raw -> bulletsOrNone(raw, 4, "(add the application activity)") + "\n", "\u2022 [Write the application activity]\n\n", ""));
        }

        s.add(text("Summary\n"));
        s.add(ai("Summary", "", base + "Write a 2-sentence summary of the lesson. Begin with: Highlight the lesson by emphasizing that. Output only the sentences.",
                100, raw -> {
                    String t = oneLine(raw);
                    if (!t.toLowerCase().startsWith("highlight")) t = "Highlight the lesson by emphasizing that " + (t.isEmpty() ? "[write the key message of the lesson]." : Character.toLowerCase(t.charAt(0)) + t.substring(1));
                    return t + "\n\n";
                }, "Highlight the lesson by emphasizing that [write the key message of the lesson].\n\n", ""));

        s.add(text("IV. EVALUATION\n"));
        if (evaluation.isEmpty()) {
            s.add(ai("Evaluation", "", base + "Design a group activity to evaluate this lesson for 4 groups. Use EXACTLY these labels, each on its own line:\n"
                            + "ACTIVITY: a short creative title\nINSTRUCTIONS: 2 sentences\nGROUP 1: the task for group 1\nGROUP 2: the task for group 2\nGROUP 3: the task for group 3\nGROUP 4: the task for group 4\nOUTPUT: the expected output",
                    330, DocBuilders::evaluationText, "Group Activity: [title]\nInstructions: [write the instructions]\nAssigned Themes:\n\u2022 Group 1: [task]\n\u2022 Group 2: [task]\n\u2022 Group 3: [task]\n\u2022 Group 4: [task]\nExpected Output: [expected output]\n\n", ""));
        } else {
            s.add(text(evaluation + "\n\n"));
        }

        s.add(text("V. ASSIGNMENT\n"));
        if (assignment.isEmpty()) {
            s.add(ai("Assignment", "", base + "Write ONE take-home assignment for learners in 2 sentences. Output only the assignment.",
                    90, raw -> oneLine(raw) + "\n", "[Write the assignment]\n", ""));
        } else {
            s.add(text(assignment + "\n"));
        }
        return s;
    }

    static String evaluationText(String raw) {
        Map<String, String> m = labeled(raw, "ACTIVITY", "INSTRUCTIONS", "GROUP 1", "GROUP 2", "GROUP 3", "GROUP 4", "OUTPUT");
        String act = m.getOrDefault("ACTIVITY", "").replaceAll("^[\"\u201C]|[\"\u201D]$", "");
        StringBuilder sb = new StringBuilder();
        sb.append("Group Activity: \u201C").append(act.isEmpty() ? "[title]" : act).append("\u201D\n");
        sb.append("Instructions: ").append(m.getOrDefault("INSTRUCTIONS", "[write the instructions]")).append('\n');
        sb.append("Assigned Themes:\n");
        for (int g = 1; g <= 4; g++) sb.append("\u2022 Group ").append(g).append(": ").append(m.getOrDefault("GROUP " + g, "[task]")).append('\n');
        sb.append("Expected Output: ").append(m.getOrDefault("OUTPUT", "[expected output]")).append("\n\n");
        return sb.toString();
    }

    // ================================================================ syllabus

    record Outcome(String text, List<String> indicators) {}
    record Unit(String label, String topic, String hours, boolean exam) {}

    /** A line without bullet starts a new outcome; bullet lines belong to the outcome above them. */
    static List<Outcome> parseOutcomes(String text) {
        List<Outcome> out = new ArrayList<>();
        Outcome cur = null;
        for (String line : nz(text).split("\n")) {
            String t = line.strip();
            if (t.isEmpty()) continue;
            if (t.matches("^[\u2022\\-*+]\\s*.*") && cur != null) {
                String ind = t.replaceFirst("^[\u2022\\-*+]\\s*", "");
                if (!ind.isEmpty()) cur.indicators().add(ind);
            } else {
                cur = new Outcome(t.replaceFirst("^\\d{1,2}[.)]\\s+", ""), new ArrayList<>());
                out.add(cur);
            }
        }
        return out;
    }

    /** "label | topic | hours" per line; "EXAM | name | dates" for examinations. */
    static List<Unit> parseUnits(String text) {
        List<Unit> out = new ArrayList<>();
        for (String line : nz(text).split("\n")) {
            String t = line.strip();
            if (t.isEmpty()) continue;
            String[] p = t.split("\\|", -1);
            for (int i = 0; i < p.length; i++) p[i] = p[i].strip();
            if (p[0].equalsIgnoreCase("EXAM")) out.add(new Unit(p.length > 1 ? p[1] : "Examination", "", p.length > 2 ? p[2] : "", true));
            else if (p.length == 1) out.add(new Unit("", p[0], "", false));
            else out.add(new Unit(p[0], p[1], p.length > 2 ? p[2] : "", false));
        }
        return out;
    }

    /** v: code,title,credits,desc,sdg,hours,days,time,consult,prereq,outcomes,units,references,extra. p: the institution profile. */
    static List<Step> syllabusSteps(Map<String, String> v, Map<String, String> p, boolean detail) {
        String code = nz(v.get("code")), title = nz(v.get("title")), sdg = nz(v.get("sdg")), extra = nz(v.get("extra"));
        String course = (code.isEmpty() ? "" : code + " \u2013 ") + title;
        List<Outcome> outcomes = parseOutcomes(v.get("outcomes"));
        List<Unit> units = parseUnits(v.get("units"));
        List<String> refs = items(v.get("references"));
        String sdgShort = sdg.isEmpty() ? "" : sdg.split(";")[0].strip();

        String base = "You are a college instructor writing a course syllabus. Course: " + course + "."
                + (nz(v.get("desc")).isEmpty() ? "" : " Description: " + nz(v.get("desc")) + ".")
                + (extra.isEmpty() ? "" : " Additional requirements: " + extra + ".")
                + " Use plain text only (no markdown, no asterisks). ";

        List<Step> s = new ArrayList<>();
        StringBuilder head = new StringBuilder();
        for (String k : new String[]{"institution", "address", "college"}) if (!nz(p.get(k)).isEmpty()) head.append(nz(p.get(k))).append('\n');
        head.append("\nCOURSE SYLLABUS: ").append(course).append("\n\n");
        head.append("VISION\n").append(nz(p.get("vision"))).append("\n\n");
        head.append("MISSION\n").append(nz(p.get("mission"))).append("\n\n");
        head.append("CORE VALUES\n").append(nz(p.get("values"))).append("\n\n");
        head.append("| Course Code | ").append(cell(code)).append(" |\n");
        head.append("| Course Title | ").append(cell(title)).append(" |\n");
        head.append("| Course Credits | ").append(cell(v.get("credits"))).append(" |\n");
        s.add(text(head.toString()));
        if (nz(v.get("desc")).isEmpty()) {
            s.add(ai("Course description", "| Course Description | ", base + "Write a 2-sentence course description. Begin with: This course. Output only the sentences.",
                    110, raw -> cell(oneLine(raw)) + " |\n", "[Write the course description] |\n", ""));
        } else {
            s.add(text("| Course Description | " + cell(v.get("desc")) + " |\n"));
        }
        StringBuilder info = new StringBuilder();
        info.append("| SDG Focus | ").append(cell(sdg)).append(" |\n");
        info.append("| Contact Hours/Week | ").append(cell(v.get("hours"))).append(" |\n");
        info.append("| Days | ").append(cell(v.get("days"))).append(" |\n");
        info.append("| Time | ").append(cell(v.get("time"))).append(" |\n");
        info.append("| Consultation Hours | ").append(cell(v.get("consult"))).append(" |\n");
        info.append("| Pre-requisite | ").append(cell(v.get("prereq"))).append(" |\n");
        if (!nz(p.get("peo")).isEmpty()) info.append("| Program Educational Objectives/ Institutional Outcomes | ").append(cell(p.get("peo"))).append(" |\n");
        info.append('\n');
        s.add(text(info.toString()));

        // program outcomes (from the profile)
        StringBuilder po = new StringBuilder("PROGRAM OUTCOMES\n| Program Outcomes | Program Indicators |\n|---|---|\n");
        for (Outcome o : parseOutcomes(p.get("program_outcomes")))
            po.append("| ").append(cell(o.text())).append(" | ").append(cell(join(prefixAll(o.indicators())))).append(" |\n");
        po.append('\n');
        s.add(text(po.toString()));

        // course outcomes + indicators
        s.add(text("COURSE OUTCOMES\n| Course Outcomes | Course Indicators |\n|---|---|\n"));
        for (Outcome o : outcomes) {
            if (!o.indicators().isEmpty()) {
                s.add(text("| " + cell(o.text()) + " | " + cell(join(prefixAll(o.indicators()))) + " |\n"));
            } else {
                s.add(ai("Indicators: " + shorten(o.text()), "| " + cell(o.text()) + " | ",
                        base + "Course outcome: " + o.text() + " Write exactly 3 course indicators (observable behaviors) for this course outcome. Each starts with a verb, one per line, no numbering. Output only the 3 lines.",
                        170, raw -> cell(join(prefixAll(firstN(items(raw), 3)))) + " |\n", "[Write the course indicators] |\n", ""));
            }
        }
        s.add(text("\n"));

        // outline
        StringBuilder outline = new StringBuilder("COURSE OUTLINE AND TIMEFRAME\n");
        for (Unit u : units) {
            if (u.exam()) outline.append("| ").append(cell(u.label() + (u.hours().isEmpty() ? "" : ": " + u.hours()))).append(" | |\n");
            else outline.append("| ").append(cell(u.label())).append(" | ").append(cell(u.topic())).append(" |\n");
        }
        outline.append('\n');
        s.add(text(outline.toString()));

        // alignment with summative assessment tasks
        s.add(text("ALIGNMENT OF COURSE OUTCOMES WITH SUMMARY ASSESSMENT TASKS\n| Course Outcomes | Summative Assessment Task | Details |\n|---|---|---|\n"));
        for (Outcome o : outcomes) {
            if (!detail) {
                s.add(text("| " + cell(o.text()) + " | [Add the assessment tasks] | [Add the details] |\n"));
                continue;
            }
            s.add(ai("Assessment tasks: " + shorten(o.text()), "",
                    base + "Course outcome: " + o.text() + " Name 2 or 3 summative assessment tasks for this outcome (names only, separated by commas) and describe them in 2 sentences. Use EXACTLY two labels:\nTASKS: ...\nDETAILS: ...",
                    190, raw -> {
                        Map<String, String> m = labeled(raw, "TASKS", "DETAILS");
                        return "| " + cell(o.text()) + " | " + cell(m.getOrDefault("TASKS", "[Add the assessment tasks]")) + " | "
                                + cell(m.getOrDefault("DETAILS", "[Add the details]")) + " |\n";
                    }, "| " + cell(o.text()) + " | [Add the assessment tasks] | [Add the details] |\n", ""));
        }
        s.add(text("\n"));

        // learning plan
        s.add(text("LEARNING PLAN\n| Desired Learning Outcomes | Content Area | Resources/Materials | Teaching and Learning Activities: Synchronous | Teaching and Learning Activities: Asynchronous | Assessment Tasks | References | Time Frame and Contact Hours |\n|---|---|---|---|---|---|---|---|\n"));
        String refCell = cell(join(refs));
        for (Unit u : units) {
            if (u.exam()) {
                s.add(text("| " + cell(u.label().toUpperCase() + (u.hours().isEmpty() ? "" : " (" + u.hours() + ")")) + " | | | | | | | |\n"));
                continue;
            }
            String content = (u.label().isEmpty() ? "" : u.label() + (u.label().matches("(?i)unit.*") ? ". " : ": ")) + u.topic()
                    + (sdgShort.isEmpty() ? "" : " (" + sdgShort + ")");
            String hours = cell(u.hours());
            if (!detail) {
                s.add(text("| [Write the learning outcomes] | " + cell(content) + " | Lecture Notes/Handouts // PPT | [Add synchronous activities] | [Add asynchronous activities] | [Add assessment tasks] | " + refCell + " | " + hours + " |\n"));
                continue;
            }
            String ph = "| [Write the learning outcomes] | " + cell(content) + " | Lecture Notes/Handouts // PPT | [Add synchronous activities] | [Add asynchronous activities] | [Add assessment tasks] | " + refCell + " | " + hours + " |\n";
            s.add(ai("Learning plan: " + shorten((u.label().isEmpty() ? "" : u.label() + " ") + u.topic()), "",
                    base + "Unit: " + (u.label().isEmpty() ? "" : u.label() + " - ") + u.topic() + ". Write the learning plan for this unit. Use EXACTLY these five labels, each at the start of a line, with the items after each label separated by semicolons and no other text:\n"
                            + "OUTCOMES: four learner outcomes, each starting with a verb (Explain..., Apply...)\n"
                            + "RESOURCES: teaching resources and materials\n"
                            + "SYNCHRONOUS: three class activities\n"
                            + "ASYNCHRONOUS: two or three activities done outside class\n"
                            + "ASSESSMENT: two or three assessment tasks",
                    300, raw -> {
                        Map<String, String> m = labeled(raw, "OUTCOMES", "RESOURCES", "SYNCHRONOUS", "ASYNCHRONOUS", "ASSESSMENT");
                        List<String> outc = split(m.get("OUTCOMES"));
                        String outCell = outc.isEmpty() ? "[Write the learning outcomes]" : "At the end of the unit, the students can: // " + letter(firstN(outc, 6));
                        List<String> res = split(m.get("RESOURCES"));
                        return "| " + cell(outCell) + " | " + cell(content) + " | " + cell(res.isEmpty() ? "Lecture Notes/Handouts // PPT" : join(res))
                                + " | " + cell(listOr(m.get("SYNCHRONOUS"), "[Add synchronous activities]"))
                                + " | " + cell(listOr(m.get("ASYNCHRONOUS"), "[Add asynchronous activities]"))
                                + " | " + cell(listOr(m.get("ASSESSMENT"), "[Add assessment tasks]"))
                                + " | " + refCell + " | " + hours + " |\n";
                    }, ph, ""));
        }
        s.add(text("\n"));

        StringBuilder tail = new StringBuilder("SUGGESTED ADDITIONAL REFERENCES\n");
        for (String r : refs) tail.append("\u2022 ").append(r).append('\n');
        tail.append("\nCOURSE POLICIES AND INCLUSIVITY\n").append(nz(p.get("policies"))).append("\n\n");
        tail.append("GRADING SYSTEM\n").append(nz(p.get("grading"))).append("\n\n");
        tail.append("COURSE ASSESSMENT MEASURES\n").append(nz(p.get("measures"))).append("\n\n");
        tail.append("CONTINUOUS QUALITY IMPROVEMENT MEASURES\n").append(nz(p.get("cqi"))).append("\n\n");
        tail.append("| Prepared by: | Reviewed by: | Noted: |\n|---|---|---|\n| ")
                .append(cell(nz(p.get("prep_name")) + "\n" + nz(p.get("prep_title")))).append(" | ")
                .append(cell(nz(p.get("rev_name")) + "\n" + nz(p.get("rev_title")))).append(" | ")
                .append(cell(nz(p.get("noted_name")) + "\n" + nz(p.get("noted_title")))).append(" |\n");
        s.add(text(tail.toString()));
        return s;
    }

    private static List<String> prefixAll(List<String> l) {
        List<String> o = new ArrayList<>();
        for (String x : l) o.add("\u2022 " + x);
        return o;
    }

    private static <T> List<T> firstN(List<T> l, int n) { return l.size() <= n ? l : new ArrayList<>(l.subList(0, n)); }

    private static String listOr(String s, String fallback) {
        List<String> l = split(s);
        return l.isEmpty() ? fallback : join(l);
    }

    private static String shorten(String s) { return s.length() > 48 ? s.substring(0, 47) + "\u2026" : s; }
}
