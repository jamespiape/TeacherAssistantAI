package com.teacherassistant;

import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Talks to the local Ollama server. Responses are streamed so the text appears while it is being written. */
public class GeneratorService {
    public record ConnectionInfo(boolean online, List<String> models) {}

    private static final String BASE = "http://localhost:11434";
    private static final String CHAT_SYSTEM = "You are a helpful assistant for school teachers. Give practical, age-appropriate, "
            + "classroom-ready suggestions. Keep answers clear and well organised. Do not use markdown tables.";

    private volatile String model = "llama3.2:3b";
    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public String getModel() { return model; }
    public void setModel(String m) { if (m != null && !m.isBlank()) model = m; }

    /** Quick check whether Ollama is running, and which models are installed. */
    public ConnectionInfo check() {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create(BASE + "/api/tags")).timeout(Duration.ofSeconds(4)).GET().build();
            HttpResponse<String> resp = client.send(r, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return new ConnectionInfo(false, List.of());
            Set<String> names = new LinkedHashSet<>();
            Matcher m = Pattern.compile("\"name\"\\s*:\\s*\"([^\"]+)\"").matcher(resp.body());
            while (m.find()) names.add(m.group(1));
            return new ConnectionInfo(true, new ArrayList<>(names));
        } catch (Exception e) {
            return new ConnectionInfo(false, List.of());
        }
    }

    // ------------------------------------------------------------ streaming

    public void generate(String prompt, int maxTokens, Consumer<String> onChunk, BooleanSupplier cancelled) throws Exception {
        String body = "{\"model\":\"" + jsonEscape(model) + "\",\"stream\":true,\"keep_alive\":\"15m\","
                + "\"options\":{\"num_predict\":" + maxTokens + "},\"prompt\":\"" + jsonEscape(prompt) + "\"}";
        post("/api/generate", body, "response", onChunk, cancelled);
    }

    /** history: list of {role, content}. */
    public void chat(List<String[]> history, int maxTokens, Consumer<String> onChunk, BooleanSupplier cancelled) throws Exception {
        StringBuilder msgs = new StringBuilder("[{\"role\":\"system\",\"content\":\"" + jsonEscape(CHAT_SYSTEM) + "\"}");
        for (String[] m : history)
            msgs.append(",{\"role\":\"").append(jsonEscape(m[0])).append("\",\"content\":\"").append(jsonEscape(m[1])).append("\"}");
        msgs.append("]");
        String body = "{\"model\":\"" + jsonEscape(model) + "\",\"stream\":true,\"keep_alive\":\"15m\","
                + "\"options\":{\"num_predict\":" + maxTokens + "},\"messages\":" + msgs + "}";
        post("/api/chat", body, "content", onChunk, cancelled);
    }

    private void post(String path, String body, String key, Consumer<String> onChunk, BooleanSupplier cancelled) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(Duration.ofMinutes(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<Stream<String>> resp;
        try {
            resp = client.send(req, HttpResponse.BodyHandlers.ofLines());
        } catch (ConnectException | HttpConnectTimeoutException e) {
            throw new IllegalStateException("Cannot connect to Ollama (localhost:11434). Start Ollama, then try again.");
        }
        try (Stream<String> lines = resp.body()) {
            if (resp.statusCode() != 200) {
                String err = extract(lines.collect(Collectors.joining("\n")), "error");
                throw new IllegalStateException(err != null ? err : "Ollama returned HTTP " + resp.statusCode());
            }
            Iterator<String> it = lines.iterator();
            while (it.hasNext()) {
                if (cancelled.getAsBoolean()) return;
                String line = it.next();
                if (line.isBlank()) continue;
                if (line.startsWith("{\"error\"")) {
                    String err = extract(line, "error");
                    throw new IllegalStateException(err != null ? err : "Ollama reported an error.");
                }
                String piece = extract(line, key);
                if (piece != null && !piece.isEmpty()) onChunk.accept(piece);
                if (line.contains("\"done\":true")) break;
            }
        }
    }

    // ------------------------------------------------------------- prompts

    public String lessonPrompt(String subject, String grade, String topic, String duration, String objectives, String notes) {
        return "Create a teacher-ready lesson plan. Subject: " + subject + ". Grade/level: " + grade + ". Topic: " + topic
                + ". Duration: " + duration + ". Learning objectives: " + objectives + ". Additional requirements: " + notes
                + ". Include title, objectives, materials, prior knowledge, lesson sequence with approximate minutes, guided practice, "
                + "independent/group activity, assessment with sample questions, differentiation, assignment, and teacher reflection. "
                + "Keep it age-appropriate and clearly label any assumptions. Use plain text with numbered section headings; "
                + "do not use markdown symbols such as ** or #.";
    }

    public String syllabusPrompt(String course, String level, String term, String weeks, String outcomes, String grading, String notes) {
        return "Draft an editable course syllabus. Course: " + course + ". Level: " + level + ". Term: " + term + ". Weeks: " + weeks
                + ". Learning outcomes: " + outcomes + ". Grading breakdown: " + grading + ". Additional requirements: " + notes
                + ". Include course description, prerequisites (if any), measurable learning outcomes, weekly schedule, "
                + "teaching-learning strategies, assessment methods, grading policy, class policies, and suggested references. "
                + "Mark items requiring teacher or institution verification. Use plain text with numbered section headings; "
                + "do not use markdown symbols such as ** or #.";
    }

    public String assessmentPrompt(String subject, String topic, String grade, String types, String difficulty, String items, String notes) {
        return "Create a ready-to-use classroom assessment. Subject: " + subject + ". Topic: " + topic + ". Grade/year: " + grade
                + ". Question types: " + types + ". Difficulty: " + difficulty + ". Total number of items: " + items
                + ". Additional requirements: " + notes
                + ". Include a title, short instructions, the items grouped by question type with points per item, an answer key, "
                + "and a simple scoring rubric for any essay items. Keep it age-appropriate. "
                + "Use plain text; do not use markdown symbols such as ** or #.";
    }

    // ------------------------------------------------------------- helpers

    /** Reads one string value from a JSON line without regular expressions (regex recursion caused StackOverflowError). */
    static String extract(String json, String key) {
        String k = "\"" + key + "\"";
        int at = json.indexOf(k);
        if (at < 0) return null;
        int i = at + k.length();
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= json.length() || json.charAt(i) != ':') return null;
        i++;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= json.length() || json.charAt(i) != '"') return null;
        StringBuilder sb = new StringBuilder();
        for (i++; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (ch == '"') break;
            if (ch == '\\' && i + 1 < json.length()) {
                char n = json.charAt(++i);
                switch (n) {
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'u':
                        if (i + 4 < json.length()) { sb.append((char) Integer.parseInt(json.substring(i + 1, i + 5), 16)); i += 4; }
                        break;
                    default: sb.append(n);
                }
            } else sb.append(ch);
        }
        return sb.toString();
    }

    static String jsonEscape(String s) {
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': b.append("\\\\"); break;
                case '"': b.append("\\\""); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                case '\b': b.append("\\b"); break;
                case '\f': b.append("\\f"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
            }
        }
        return b.toString();
    }

    /** Turns markdown-style output (**bold**, * bullets, # headings) into clean plain text for the editor and PDF. */
    public static String cleanText(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder();
        String[] lines = s.replace("\r\n", "\n").replace("\t", "    ").split("\n", -1);
        for (int n = 0; n < lines.length; n++) {
            String line = lines[n];
            String body = line.stripLeading();
            int indent = line.length() - body.length();
            body = body.replaceAll("^#{1,6}\\s*", "");
            if (body.startsWith("* ") || body.startsWith("- ") || body.startsWith("+ "))
                body = (indent >= 4 ? "\u2013 " : "\u2022 ") + body.substring(2).stripLeading();
            body = body.replace("**", "").replace("__", "");
            out.append(" ".repeat(Math.min(indent, 8))).append(body);
            if (n < lines.length - 1) out.append('\n');
        }
        return out.toString().strip();
    }

    // ---------------------------------------------- offline fallback templates

    public static String templateLesson(String subject,String grade,String topic,String duration,String objectives,String notes){return "LESSON PLAN\n\nSubject: "+subject+"\nGrade/Level: "+grade+"\nTopic: "+topic+"\nDuration: "+duration+"\n\n1. LEARNING OBJECTIVES\nBy the end of the lesson, learners should be able to:\n"+(objectives.isBlank()?"• Explain the main idea of "+topic+".\n• Give an example related to "+topic+".\n• Demonstrate understanding through an activity.":objectives)+"\n\n2. MATERIALS\n• Slides or board\n• Learning handout / textbook\n• Activity materials relevant to "+topic+"\n\n3. LESSON PROCEDURE\nA. Introduction / motivation (10% of lesson)\nConnect the topic to learners' prior knowledge. Ask: What do you already know about "+topic+"?\n\nB. Direct instruction and discussion (30%)\nExplain the key concepts of "+topic+". Provide examples and check understanding with short questions.\n\nC. Guided practice (20%)\nWork through one example with the class. Invite learners to explain their reasoning.\n\nD. Learner activity (25%)\nIn pairs or small groups, learners complete a task applying "+topic+". Teacher circulates and provides support.\n\nE. Assessment and closure (15%)\nAsk learners to summarize the main idea and answer 3–5 short questions.\n\n4. ASSESSMENT\n• Formative: oral questions and observation during activity.\n• Summative: short quiz or performance task aligned with the objectives.\nSample question: Explain one important concept from "+topic+" and give an example.\n\n5. DIFFERENTIATION\nProvide sentence starters or worked examples for learners who need support; offer an extension task for advanced learners.\n\n6. ASSIGNMENT\nWrite a short summary of "+topic+" and provide one real-life example.\n\n7. TEACHER REFLECTION\nWhich objectives were achieved? Which learners need follow-up support?\n\nAdditional requirements: "+(notes.isBlank()?"None supplied.":notes)+"\n\nTEACHER REVIEW REQUIRED: Adapt this draft to the official curriculum, learner needs, and school policies.";}
    public static String templateSyllabus(String course,String level,String term,String weeks,String outcomes,String grading,String notes){int n=12;try{n=Math.max(1,Math.min(20,Integer.parseInt(weeks.trim())));}catch(Exception ignored){}StringBuilder schedule=new StringBuilder();for(int i=1;i<=n;i++){schedule.append("Week ").append(i).append(": ").append(i==1?"Course orientation and expectations":i==n?"Review, synthesis, and final assessment":"Core concepts and applications related to the course").append("\n");}return "COURSE SYLLABUS\n\nCourse: "+course+"\nLevel: "+level+"\nTerm/Semester: "+term+"\nDuration: "+weeks+" weeks\n\n1. COURSE DESCRIPTION\nThis course introduces learners to the key concepts, skills, and applications of "+course+" through discussion, guided practice, and applied learning activities. The instructor should customize this description to the approved course catalog.\n\n2. LEARNING OUTCOMES\n"+(outcomes.isBlank()?"• Describe foundational concepts in the course.\n• Apply concepts to relevant examples or tasks.\n• Communicate learning through activities and assessments.":outcomes)+"\n\n3. TENTATIVE WEEKLY SCHEDULE\n"+schedule+"\n4. TEACHING AND LEARNING STRATEGIES\n• Short lectures and guided discussion\n• Individual and collaborative activities\n• Demonstrations, practice, and feedback\n\n5. ASSESSMENT AND GRADING\n"+(grading.isBlank()?"Suggested starting point (confirm with school policy):\n• Activities and assignments: 30%\n• Quizzes: 20%\n• Project / performance task: 25%\n• Major examination: 25%":grading)+"\n\n6. CLASS POLICIES\nFollow institutional policies for attendance, academic integrity, submission deadlines, and respectful participation. Insert the official policy text before distributing this syllabus.\n\n7. SUGGESTED REFERENCES\nAdd current textbooks, approved learning resources, and reliable references verified by the instructor. Do not distribute unverified citations.\n\nAdditional notes: "+(notes.isBlank()?"None supplied.":notes)+"\n\nREVIEW REQUIRED: Confirm the official curriculum, calendar, grading rules, policies, and references with the institution before use.";}
}
