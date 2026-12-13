package com.teacherassistant;

/** Disclaimer wording used in the app and in every generated document. */
final class Disclaimer {
    private Disclaimer() {}

    static final String HEADING = "DISCLAIMER";

    static final String DOCUMENT_TEXT =
            "This document was drafted with the help of an AI system and may contain errors, omissions, or content that does not "
            + "match your curriculum. It must be reviewed, verified, and adapted by the teacher before use, and it is not an "
            + "official document until it is approved by the institution. Please verify all references, dates, policies, and "
            + "facts. Do not enter personal student information.";

    /** Text added at the end of every generated document. */
    static String forDocument() { return HEADING + "\n" + DOCUMENT_TEXT; }

    static final String APP_TITLE = "Before you start";

    static final String APP_TEXT =
            "Teacher Assistant AI uses an AI language model that runs on this computer to draft lesson plans, syllabi, "
            + "assessments, and answers.\n\n"
            + "\u2022 AI drafts can be wrong, incomplete, or out of date. Always review, verify, and edit them before using them in class.\n"
            + "\u2022 Generated documents are not official until your institution approves them. The official curriculum, "
            + "policies, and calendar of your school always come first.\n"
            + "\u2022 Check every reference, date, and quotation. The AI may invent sources.\n"
            + "\u2022 Do not type personal information about students.\n"
            + "\u2022 You remain responsible for the final content of every document you save, print, or share.";

    static boolean accepted(SettingsService s, int userId) { return "1".equals(s.get(userId, "disclaimer_accepted", "0")); }

    /** True if the text already ends with the disclaimer (so it is not added twice). */
    static boolean present(String text) { return text != null && text.contains(HEADING + "\n" + DOCUMENT_TEXT.substring(0, 40)); }
}
