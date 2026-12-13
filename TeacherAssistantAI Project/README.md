# AI-Based Teacher Assistant for Lesson Planning and Syllabus

A Java 17 desktop starter project for Apache NetBeans. It includes teacher registration/login, SQLite storage, lesson-plan and syllabus draft generation, document management, PDF export, and optional local AI through Ollama.

## Requirements
- JDK 17 or later
- Apache NetBeans with Maven support
- Internet once to download Maven dependencies
- Optional local AI: Ollama + `llama3.2:3b`

## Open in NetBeans
1. Extract the ZIP.
2. Open NetBeans → File → Open Project.
3. Select the extracted `TeacherAssistantAI` folder (the folder containing `pom.xml`).
4. Wait for Maven dependencies to load.
5. Right-click the project → Run, or run `com.teacherassistant.Main`.

## Local AI setup (free, optional)
1. Install Ollama from https://ollama.com/download.
2. Open a terminal/Command Prompt and run: `ollama pull llama3.2:3b`
3. Ensure Ollama is running, then use the app's lesson-plan or syllabus generator.
4. The app calls `http://localhost:11434/api/generate`. No API key is used.
5. If Ollama is not available, generation falls back to a clearly labelled template draft.

The local model download requires internet and disk space. Performance depends on RAM/CPU. If your computer cannot run the model, use template mode for the prototype or try a smaller model supported by your hardware and update the model name in `GeneratorService.java`.

## Database
The app creates the SQLite database automatically at:
`~/.teacher-assistant-ai/teacher_assistant.db`
On Windows this is typically inside your user profile directory. `schema.sql` documents the tables.

## Notes
- This is a functional MVP, not a production-ready school system.
- AI-generated teaching content must be checked against the official curriculum, school policies, and accurate references.
- The password implementation is included for a classroom prototype; production systems should use a dedicated password-hashing algorithm such as Argon2id or bcrypt.
- PDF export uses PDFBox and is designed for concise documents; the current exporter reports an error if the content exceeds one page.
