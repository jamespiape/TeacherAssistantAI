package com.teacherassistant;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

/**
 * Turns the document text into a PDF. Besides plain paragraphs it understands:
 *  - a centered header block at the very top (institution name, "LESSON PLAN"),
 *  - headings (ALL CAPS lines, "I. OBJECTIVES", "COURSE SYLLABUS: ..."),
 *  - bold labels ("Title: ..."), bullets and numbered lines,
 *  - tables written as | cell | cell | rows (a |---|---| line marks the first row as the header; " // " starts a new line in a cell).
 * Tables with six or more columns switch the whole document to landscape, like the syllabus format.
 */
public class PdfService {

    private PDFont regular, bold;

    public void export(String title, String content, Path destination) throws IOException {
        export(title, content, destination, null, null);
    }

    public void export(String title, String content, Path destination, String logoLeft, String logoRight) throws IOException {
        List<Block> blocks = parse(content);
        boolean headerBlock = !blocks.isEmpty() && blocks.get(0).kind == Kind.HEADER;
        int maxCols = 0;
        for (Block b : blocks) if (b.kind == Kind.TABLE) maxCols = Math.max(maxCols, b.cols);
        boolean landscape = maxCols >= 6;

        try (PDDocument doc = new PDDocument()) {
            regular = fontRegular();
            bold = fontBold();
            Canvas cv = new Canvas(doc, landscape);
            cv.newPage();
            if (!headerBlock) {
                cv.ensure(30);
                cv.text(safe(title), bold, 14, cv.left, cv.y - 14);
                cv.y -= 30;
            }
            for (Block b : blocks) {
                switch (b.kind) {
                    case HEADER -> header(cv, b, logoLeft, logoRight);
                    case SPACER -> cv.y -= 6;
                    case HEADING -> {
                        cv.ensure(34);
                        cv.y -= 6;
                        for (String l : wrap(safe(b.text), bold, 11, cv.width)) { cv.ensure(15); cv.text(l, bold, 11, cv.left, cv.y - 11); cv.y -= 15; }
                    }
                    case SUBHEADING -> {
                        cv.ensure(28);
                        for (String l : wrap(safe(b.text), bold, 10, cv.width)) { cv.ensure(14); cv.text(l, bold, 10, cv.left, cv.y - 10); cv.y -= 14; }
                    }
                    case TEXT -> paragraph(cv, b.text);
                    case TABLE -> table(cv, b);
                }
            }
            cv.close();
            doc.save(destination.toFile());
        }
    }

    // ---------------------------------------------------------------- fonts

    private static PDFont fontRegular() { return new PDType1Font(Standard14Fonts.FontName.HELVETICA); }
    private static PDFont fontBold() { return new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD); }

    // ---------------------------------------------------------------- parsing

    private enum Kind { HEADER, HEADING, SUBHEADING, TEXT, TABLE, SPACER }

    private static final class Block {
        Kind kind;
        String text;
        List<String> lines;          // header lines
        List<String[]> rows;         // table rows
        boolean headerRow;
        int cols;
    }

    static List<Block> parse(String content) {
        List<Block> out = new ArrayList<>();
        String[] lines = (content == null ? "" : content).split("\\R", -1);
        int i = 0;
        while (i < lines.length && lines[i].isBlank()) i++;

        // centered header block: up to 4 short lines followed by a blank line
        int j = i;
        while (j < lines.length && !lines[j].isBlank() && !lines[j].trim().startsWith("|")) j++;
        int n = j - i;
        boolean headerOk = n >= 1 && n <= 4 && j < lines.length && lines[j].isBlank();
        for (int k = i; headerOk && k < j; k++) if (lines[k].length() > 70) headerOk = false;
        if (headerOk) {
            Block h = new Block();
            h.kind = Kind.HEADER;
            h.lines = new ArrayList<>();
            for (int k = i; k < j; k++) h.lines.add(lines[k].strip());
            out.add(h);
            i = j;
        }

        boolean lastSpacer = false;
        while (i < lines.length) {
            String line = lines[i];
            if (line.isBlank()) {
                if (!lastSpacer) { Block b = new Block(); b.kind = Kind.SPACER; out.add(b); lastSpacer = true; }
                i++;
                continue;
            }
            boolean afterBlank = lastSpacer || out.isEmpty() || out.get(out.size() - 1).kind == Kind.HEADER;
            lastSpacer = false;
            if (line.trim().startsWith("|")) {
                Block t = new Block();
                t.kind = Kind.TABLE;
                t.rows = new ArrayList<>();
                while (i < lines.length && lines[i].trim().startsWith("|")) {
                    String[] cells = splitRow(lines[i]);
                    boolean sep = cells.length > 0;
                    for (String c : cells) if (!c.matches(":?-{2,}:?")) sep = false;
                    if (sep && !t.rows.isEmpty()) { if (t.rows.size() == 1) t.headerRow = true; }
                    else if (!sep) t.rows.add(cells);
                    i++;
                }
                for (String[] r : t.rows) t.cols = Math.max(t.cols, r.length);
                out.add(t);
                continue;
            }
            Block b = new Block();
            b.text = line;
            b.kind = afterBlank && isHeading(line) ? Kind.HEADING : afterBlank && isSubheading(line) || isNumberedSub(line) ? Kind.SUBHEADING : Kind.TEXT;
            out.add(b);
            i++;
        }
        return out;
    }

    private static String[] splitRow(String line) {
        String t = line.trim();
        if (t.startsWith("|")) t = t.substring(1);
        if (t.endsWith("|")) t = t.substring(0, t.length() - 1);
        String[] c = t.split("\\|", -1);
        for (int k = 0; k < c.length; k++) c[k] = c[k].strip();
        return c;
    }

    static boolean isHeading(String line) {
        String t = line.strip();
        if (t.length() > 100 || t.startsWith("\u2022")) return false;
        if (t.startsWith("COURSE SYLLABUS")) return true;
        int letters = 0, upper = 0;
        for (char ch : t.toCharArray()) if (Character.isLetter(ch)) { letters++; if (Character.isUpperCase(ch)) upper++; }
        if (letters >= 4 && upper >= 0.85 * letters && !t.endsWith(".") && !t.contains(": ")) return true;
        return t.matches("^[IVX]{1,4}\\.\\s+[A-Z][A-Z /&,-]+$");
    }

    private static boolean isSubheading(String line) {
        String t = line.strip();
        return t.matches("^\\d{1,2}\\.\\s+[A-Z][A-Za-z\\- ]{2,45}$") || t.equals("Summary");
    }

    private static boolean isNumberedSub(String line) { return line.strip().matches("^\\d{1,2}\\.\\s+[A-Z][A-Za-z\\- ]{2,45}$"); }

    // ---------------------------------------------------------------- drawing

    /** Page handling and basic drawing. */
    private final class Canvas {
        final PDDocument doc;
        final boolean landscape;
        final float pageW, pageH, left, width, top, bottom;
        PDPage page;
        PDPageContentStream cs;
        float y;
        int pageNo = 0;

        Canvas(PDDocument doc, boolean landscape) {
            this.doc = doc;
            this.landscape = landscape;
            pageW = landscape ? 792 : 612;
            pageH = landscape ? 612 : 792;
            float margin = landscape ? 36 : 54;
            left = margin;
            width = pageW - 2 * margin;
            top = pageH - margin;
            bottom = margin + 8;
        }

        void newPage() throws IOException {
            if (cs != null) { footer(); cs.close(); }
            page = new PDPage(new PDRectangle(pageW, pageH));
            doc.addPage(page);
            cs = new PDPageContentStream(doc, page);
            pageNo++;
            y = top;
        }

        void footer() throws IOException {
            String s = "Page " + pageNo;
            text(s, regular, 8, pageW / 2 - width(s, regular, 8) / 2, 24);
        }

        void ensure(float needed) throws IOException {
            if (y - needed < bottom) newPage();
        }

        void close() throws IOException {
            if (cs != null) { footer(); cs.close(); cs = null; }
        }

        void text(String s, PDFont f, float size, float x, float baseline) throws IOException {
            if (s.isEmpty()) return;
            cs.beginText();
            cs.setFont(f, size);
            cs.newLineAtOffset(x, baseline);
            cs.showText(s);
            cs.endText();
        }
    }

    private static float width(String s, PDFont f, float size) {
        try { return f.getStringWidth(s) / 1000f * size; } catch (Exception e) { return s.length() * size * 0.5f; }
    }

    private void header(Canvas cv, Block b, String logoLeft, String logoRight) throws IOException {
        float lineH = 16;
        float blockH = Math.max(b.lines.size() * lineH, 0);
        PDImageXObject left = loadLogo(cv.doc, logoLeft), right = loadLogo(cv.doc, logoRight);
        float logoH = (left != null || right != null) ? 62 : 0;
        cv.ensure(Math.max(blockH, logoH) + 12);
        float topY = cv.y;
        float h = Math.max(blockH, logoH);
        if (left != null) drawLogo(cv, left, cv.left, topY - h / 2 - logoH / 2, logoH);
        if (right != null) drawLogo(cv, right, cv.left + cv.width, topY - h / 2 - logoH / 2, logoH, true);
        float ty = topY - (h - blockH) / 2;
        for (int k = 0; k < b.lines.size(); k++) {
            String s = safe(b.lines.get(k));
            PDFont f = (k == 0 || (k == b.lines.size() - 1 && b.lines.size() >= 3)) ? bold : regular;
            float size = (b.lines.size() == 1) ? 16 : (k == 0 ? 13 : 11);
            cv.text(s, f, size, cv.left + cv.width / 2 - width(s, f, size) / 2, ty - 12 - k * lineH);
        }
        cv.y = topY - h - 10;
    }

    private PDImageXObject loadLogo(PDDocument doc, String path) {
        if (path == null || path.isBlank()) return null;
        try {
            File f = new File(path.trim());
            return f.isFile() ? PDImageXObject.createFromFile(f.getPath(), doc) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void drawLogo(Canvas cv, PDImageXObject img, float x, float y, float h) throws IOException { drawLogo(cv, img, x, y, h, false); }

    private void drawLogo(Canvas cv, PDImageXObject img, float x, float y, float h, boolean alignRight) throws IOException {
        float w = h * img.getWidth() / Math.max(1f, img.getHeight());
        cv.cs.drawImage(img, alignRight ? x - w : x, y, w, h);
    }

    private void paragraph(Canvas cv, String raw) throws IOException {
        String line = safe(raw);
        float size = 10, leading = 13;
        String indentLead = "";
        String t = line;
        // hanging indent for bullets and numbered lines
        java.util.regex.Matcher bm = java.util.regex.Pattern.compile("^(\\s*)((?:[\u2022\u2013\\-]|\\d{1,2}[.)]|[a-z][.)])\\s+)(.*)$").matcher(line);
        float x = cv.left;
        float hang = 0;
        if (bm.matches()) {
            x += width(bm.group(1), regular, size);
            String marker = bm.group(2);
            hang = width(marker, regular, size);
            t = bm.group(3);
            cv.ensure(leading);
            cv.text(marker.strip(), regular, size, x, cv.y - size);
            x += hang;
        } else {
            int lead = 0;
            while (lead < line.length() && line.charAt(lead) == ' ') lead++;
            x += Math.min(lead, 12) * 3;
            t = line.strip();
        }
        // bold label ("Title: text")
        java.util.regex.Matcher lm = java.util.regex.Pattern.compile("^([A-Z][A-Za-z /&()'\\-]{1,30}):\\s+(.*)$").matcher(t);
        float avail = cv.left + cv.width - x;
        if (!bm.matches() && lm.matches()) {
            String label = lm.group(1) + ":";
            float lw = width(label + " ", bold, size);
            List<String> rest = wrapFirst(lm.group(2), regular, size, avail - lw, avail);
            for (int k = 0; k < rest.size(); k++) {
                cv.ensure(leading);
                if (k == 0) { cv.text(label, bold, size, x, cv.y - size); cv.text(rest.get(0), regular, size, x + lw, cv.y - size); }
                else cv.text(rest.get(k), regular, size, x, cv.y - size);
                cv.y -= leading;
            }
            return;
        }
        List<String> wrapped = wrap(t, regular, size, avail);
        for (int k = 0; k < wrapped.size(); k++) {
            cv.ensure(leading);
            cv.text(wrapped.get(k), regular, size, x, cv.y - size);
            cv.y -= leading;
        }
        if (bm.matches() && wrapped.isEmpty()) cv.y -= leading;
    }

    // ---------------------------------------------------------------- tables

    private void table(Canvas cv, Block tb) throws IOException {
        int cols = Math.max(1, tb.cols);
        float size = cv.landscape ? 8f : 9f, leading = size + 2.5f, pad = 3.5f;
        boolean header = tb.headerRow;
        float total = cv.width;

        // column widths from content
        float[] demand = new float[cols];
        for (int c = 0; c < cols; c++) {
            int max = 0, sum = 0, cnt = 0;
            for (String[] r : tb.rows) {
                String s = c < r.length ? r[c] : "";
                int longest = 0;
                for (String part : s.split("\\s+//\\s+")) longest = Math.max(longest, part.length());
                max = Math.max(max, Math.min(longest, 70));
                sum += s.length(); cnt++;
            }
            float avg = cnt == 0 ? 0 : sum / (float) cnt;
            demand[c] = Math.max(9f, Math.min(48f, 0.55f * max + 0.45f * Math.min(avg, 70)));
        }
        float dsum = 0;
        for (float d : demand) dsum += d;
        float[] w = new float[cols];
        float minW = Math.min(52f, total / cols);
        float used = 0;
        for (int c = 0; c < cols; c++) { w[c] = Math.max(minW, total * demand[c] / dsum); used += w[c]; }
        float scale = total / used;
        for (int c = 0; c < cols; c++) w[c] *= scale;

        boolean keyValue = !header && cols == 2;
        if (keyValue) { float w0 = Math.min(w[0], total * 0.24f); w[1] = total - w0; w[0] = w0; }

        // never cut a word in the middle just because its column is narrow
        float[] minWs = new float[cols];
        for (String[] r : tb.rows)
            for (int c = 0; c < cols && c < r.length; c++)
                for (String word : safe(r[c]).split("\\s+"))
                    if (!word.equals("//")) minWs[c] = Math.max(minWs[c], width(word, bold, size) + 2 * pad + 1);
        boolean[] fixed = new boolean[cols];
        float fixedSum = 0, freeSum = 0;
        for (int c = 0; c < cols; c++) {
            float m = Math.min(minWs[c], total * 0.22f);
            if (w[c] < m) { w[c] = m; fixed[c] = true; fixedSum += m; } else freeSum += w[c];
        }
        if (fixedSum > 0 && freeSum > 0) {
            float k = (total - fixedSum) / freeSum;
            for (int c = 0; c < cols; c++) if (!fixed[c]) w[c] *= k;
        }
        for (int r = 0; r < tb.rows.size(); r++) {
            String[] row = tb.rows.get(r);
            boolean isHeader = header && r == 0;
            boolean merged = cols > 1 && row.length > 0 && !row[0].isEmpty();
            for (int c = 1; c < cols && merged; c++) if (c < row.length && !row[c].isEmpty()) merged = false;
            if (cols == 2 && keyValue) merged = false;
            if (merged && cols > 1 && isHeader) merged = false;

            // wrap every cell
            List<List<String>> cell = new ArrayList<>();
            for (int c = 0; c < cols; c++) {
                String text = merged ? (c == 0 ? row[0] : "") : (c < row.length ? row[c] : "");
                PDFont f = (isHeader || merged || (keyValue && c == 0)) ? bold : regular;
                float cw = (merged ? total : w[c]) - 2 * pad;
                List<String> lines = new ArrayList<>();
                for (String part : safe(text).split("\\s+//\\s+")) {
                    if (part.isBlank()) { if (!text.isBlank()) lines.add(""); continue; }
                    boolean bullet = part.startsWith("\u2022");
                    List<String> wr = wrap(part, f, size, cw);
                    for (int k = 0; k < wr.size(); k++) lines.add((bullet && k > 0 ? "  " : "") + wr.get(k));
                }
                if (merged && c > 0) lines.clear();
                cell.add(lines);
            }
            int totalLines = 1;
            for (List<String> l : cell) totalLines = Math.max(totalLines, l.size());

            int done = 0;
            while (done < totalLines) {
                float avail = cv.y - cv.bottom - 2 * pad;
                int fit = (int) Math.floor(avail / leading);
                int remaining = totalLines - done;
                if (fit < Math.min(remaining, 2)) {
                    cv.newPage();
                    if (header && !isHeader) drawHeaderRow(cv, tb.rows.get(0), w, size, leading, pad);
                    continue;
                }
                int take = Math.min(remaining, fit);
                float h = take * leading + 2 * pad;
                float yTop = cv.y;
                drawRow(cv, cell, w, merged ? total : 0, done, take, yTop, h, size, leading, pad,
                        isHeader || merged, isHeader || merged ? 0.92f : 1f, keyValue);
                cv.y -= h;
                done += take;
                if (done < totalLines) {
                    cv.newPage();
                    if (header && !isHeader) drawHeaderRow(cv, tb.rows.get(0), w, size, leading, pad);
                }
            }
        }
        cv.y -= 8;
    }

    private void drawHeaderRow(Canvas cv, String[] row, float[] w, float size, float leading, float pad) throws IOException {
        List<List<String>> cell = new ArrayList<>();
        int lines = 1;
        for (int c = 0; c < w.length; c++) {
            List<String> l = wrap(safe(c < row.length ? row[c] : ""), bold, size, w[c] - 2 * pad);
            cell.add(l);
            lines = Math.max(lines, l.size());
        }
        float h = lines * leading + 2 * pad;
        drawRow(cv, cell, w, 0, 0, lines, cv.y, h, size, leading, pad, true, 0.92f, false);
        cv.y -= h;
    }

    private void drawRow(Canvas cv, List<List<String>> cell, float[] w, float mergedWidth, int from, int count, float yTop,
                         float h, float size, float leading, float pad, boolean useBold, float shade, boolean keyValue) throws IOException {
        float x = cv.left;
        int cols = cell.size();
        for (int c = 0; c < cols; c++) {
            float cw = mergedWidth > 0 ? mergedWidth : w[c];
            if (mergedWidth > 0 && c > 0) break;
            if (shade < 1f) {
                cv.cs.setNonStrokingColor(shade, shade, shade);
                cv.cs.addRect(x, yTop - h, cw, h);
                cv.cs.fill();
                cv.cs.setNonStrokingColor(0f, 0f, 0f);
            }
            cv.cs.setStrokingColor(0.45f, 0.45f, 0.45f);
            cv.cs.setLineWidth(0.5f);
            cv.cs.addRect(x, yTop - h, cw, h);
            cv.cs.stroke();
            List<String> lines = cell.get(c);
            PDFont f = (useBold || (keyValue && c == 0)) ? bold : regular;
            for (int k = 0; k < count && from + k < lines.size(); k++) {
                String s = lines.get(from + k);
                float tx = x + pad;
                if (mergedWidth > 0) tx = x + cw / 2 - width(s, f, size) / 2;
                // a table cell can mix: bullets stay regular, the first column of a key/value table is bold (handled by the caller)
                cv.text(s, f, size, tx, yTop - pad - size - k * leading);
            }
            x += cw;
        }
    }

    // ---------------------------------------------------------------- text utilities

    /** Word wrap by real font width. */
    static List<String> wrapStatic(String s, PDFont f, float size, float width) { return new PdfService().wrap(s, f, size, width); }

    private List<String> wrap(String s, PDFont f, float size, float width) { return wrapFirst(s, f, size, width, width); }

    private List<String> wrapFirst(String s, PDFont f, float size, float firstWidth, float width) {
        List<String> out = new ArrayList<>();
        if (s == null || s.isEmpty()) { out.add(""); return out; }
        StringBuilder line = new StringBuilder();
        float limit = firstWidth;
        for (String word : s.split(" ")) {
            if (word.isEmpty()) continue;
            String trial = line.length() == 0 ? word : line + " " + word;
            if (width(trial, f, size) <= limit || line.length() == 0 && width(word, f, size) <= limit) {
                line = new StringBuilder(trial);
                continue;
            }
            if (line.length() > 0) { out.add(line.toString()); line = new StringBuilder(); limit = width; }
            // a single very long word is broken into pieces
            String rest = word;
            while (width(rest, f, size) > limit && rest.length() > 1) {
                int cut = rest.length() - 1;
                while (cut > 1 && width(rest.substring(0, cut), f, size) > limit) cut--;
                out.add(rest.substring(0, cut));
                rest = rest.substring(cut);
                limit = width;
            }
            line = new StringBuilder(rest);
        }
        if (line.length() > 0 || out.isEmpty()) out.add(line.toString());
        return out;
    }

    /** The built-in PDF fonts use Windows-1252: keep those characters and replace anything else with a question mark. */
    static String safe(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (char ch : s.replace("\t", "    ").toCharArray()) {
            if ((ch >= 0x20 && ch <= 0x7E) || (ch >= 0xA0 && ch <= 0xFF)) sb.append(ch);
            else if (ch == '\u2022' || ch == '\u2013' || ch == '\u2014' || ch == '\u2018' || ch == '\u2019'
                    || ch == '\u201C' || ch == '\u201D' || ch == '\u2026') sb.append(ch);
            else if (ch == '\u00A0') sb.append(' ');
            else if (ch == '\n' || ch == '\r') sb.append(' ');
            else sb.append('?');
        }
        return sb.toString();
    }
}
