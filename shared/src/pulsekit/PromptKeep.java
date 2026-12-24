package pulsekit;

import java.io.File;
import java.util.List;

/**
 * After a run that saved a prompt sheet (SogniMusic and SogniVideo --saveprompt), the sheet goes
 * into the prompt library as a new version of the prompt with its name, in its category: the prompt,
 * the model and type, the reference files it names (read from the run's own inputs: SogniVideo's
 * first and last frame pictures), the result file the run made and the result text. Opening the
 * sheet later loads the pictures back as its reference files. A file over the library's 128 MB is
 * kept by name only. The programs write only the .prompt file; the library is the app's (the same
 * on the phone and the desktop; `dir` is the folder it is kept in).
 */
final class PromptKeep {
    private static final long MAX_BYTES = 128L * 1024 * 1024;

    private PromptKeep() {}

    /**
     * Everything a finished run keeps in the prompt library, as PyJav does after a run: the sheets
     * it saved (--saveprompt), MidiDrumGen's MIDI and SogniMusic's track when Drum Midi Settings
     * says so, JoinVideo's video (--addtodb) and SogniVideo's joined clip. Slow with a large result
     * (the library is encrypted as a whole): the app calls it off the main thread. Returns the log lines.
     */
    static String keepAll(File dir, JavaRun.Result result, List<String> argv, String program, boolean genToDb, boolean musicToDb) {
        return keepAll(dir, result, argv, program, genToDb, musicToDb, true);
    }

    /** keepAll; `sheets` false leaves the run's prompt sheets to PromptSave (the app asks where they go). */
    static String keepAll(File dir, JavaRun.Result result, List<String> argv, String program, boolean genToDb, boolean musicToDb, boolean sheets) {
        StringBuilder kept = new StringBuilder(sheets ? keep(dir, result, argv) : "");
        if (genToDb && "MidiDrumGen.java".equals(program)) add(kept, keepMidiDrumGen(dir, result, argv));
        if (musicToDb && "SogniMusic.java".equals(program)) add(kept, keepSogniMusic(dir, result, argv));
        if ("JoinVideo.java".equals(program)) add(kept, keepJoined(dir, result, argv));
        if ("SogniVideo.java".equals(program)) add(kept, keepMerged(dir, result));
        if ("ImageUpscaler.java".equals(program)) add(kept, keepUpscaled(dir, result, argv));
        // Midi2Wav with --addtodb: the MIDI and the SoundFont as reference files, the WAV as result file.
        if ("Midi2Wav.java".equals(program) && argv != null && argv.contains("--addtodb")) add(kept, keepRun(dir, result, argv, program));
        return kept.toString();
    }

    /** Params' "Save this run into DB": the switch PyJav takes off the program's arguments (the program never sees it). */
    static final String SAVE_RUN = "--pk-savedb";

    /**
     * Save this run into DB: a new version of the prompt named for the program (in Programs): the
     * program and every argument it ran with as its text, its first two input files as reference
     * files, the file it made as result file, and its Wrote / Succeeded / Note lines as result text.
     * Returns a line for the log, or "" for a run that failed.
     */
    static String keepRun(File dir, JavaRun.Result result, List<String> argv, String program) {
        if (dir == null || result == null || result.code != 0 || program == null) return "";
        String title = program.replaceAll("\\.(java|py|jar|class)$", "");
        StringBuilder args = new StringBuilder(program);
        List<File> inputs = new java.util.ArrayList<File>();
        JavaRun.FileOut made = made(result);
        if (made == null && result.files != null) for (JavaRun.FileOut f : result.files) if (made == null && f.bytes != null && f.bytes.length > 0) made = f;
        if (argv != null) {
            for (String a : argv) {
                if (a == null) continue;
                File f = new File(a);
                boolean file = a.indexOf('/') >= 0 && f.isFile();
                String shown = file ? f.getName() : a;
                args.append(' ').append(JavaRun.quoteArg(shown));
                // A VST plugin (vst_render.py) is a program, not a reference file: kept by name only.
                if (file && inputs.size() < 2 && (made == null || !f.getName().equals(made.name)) && !a.contains("key") && !a.toLowerCase().matches(".*\\.(dll|so|vst3|vst|component)$")) inputs.add(f);
            }
        }
        StringBuilder said = new StringBuilder();
        for (String line : (result.log == null ? "" : result.log).split("\n")) {
            String t = line.trim();
            if (t.startsWith("Wrote ") || t.startsWith("Succeeded") || t.startsWith("Note") || t.startsWith("Workflow: ")) said.append(said.length() > 0 ? "\n" : "").append(t);
        }
        StringBuilder note = new StringBuilder("Prompt library: ").append(title).append(" (Programs)");
        StringBuilder byName = new StringBuilder();
        byte[][] refs = new byte[2][];
        String[] refNames = {"", ""};
        for (int i = 0; i < inputs.size(); i++) {
            refNames[i] = inputs.get(i).getName();
            refs[i] = input(refNames[i], argv, byName);
        }
        byte[] kept = made == null ? null : made.bytes.length > MAX_BYTES ? null : made.bytes;
        try {
            PromptVault vault = PromptVault.open(dir);
            long catId = 0;
            for (PromptVault.Category c : vault.categories()) if (c.name != null && c.name.trim().equalsIgnoreCase("Programs")) catId = c.id;
            if (catId == 0) catId = vault.addCategory("Programs");
            long promptId = 0;
            for (PromptVault.Prompt p : vault.prompts(catId)) if (title.equalsIgnoreCase(p.title == null ? "" : p.title.trim())) promptId = p.id;
            if (promptId == 0) promptId = vault.addPrompt(catId, title);
            vault.addVersion(promptId, title, "", args.toString(), program, refNames[0], refs[0], refNames[1], refs[1], made == null ? "" : made.name, kept, "", said.toString());
            if (refs[0] != null) note.append(", reference ").append(refNames[0]);
            if (refs[1] != null) note.append(", ").append(refNames[1]);
            if (made != null) note.append(", result ").append(made.name).append(kept == null ? " (by name only, over 128 MB)" : "");
            if (byName.length() > 0) note.append(" (by name only: ").append(byName).append(')');
            return note.toString();
        } catch (Exception ex) {
            return "Prompt library: could not store the run (" + (ex.getMessage() == null ? ex.toString() : ex.getMessage()) + ")";
        }
    }

    private static void add(StringBuilder sb, String line) {
        if (line != null && line.length() > 0) sb.append(sb.length() > 0 ? "\n" : "").append(line);
    }

    /** Whether keepAll has anything to do for this run: a .prompt sheet, or a file one of its rules keeps. */
    static boolean hasWork(JavaRun.Result result, List<String> argv, String program, boolean genToDb, boolean musicToDb) {
        if (result == null || result.files == null || result.files.isEmpty()) return false;
        for (JavaRun.FileOut f : result.files) if (f.name != null && f.name.toLowerCase().endsWith(".prompt")) return true;
        if (genToDb && "MidiDrumGen.java".equals(program)) return true;
        if (musicToDb && "SogniMusic.java".equals(program)) return true;
        if ("JoinVideo.java".equals(program) && argv != null && argv.contains("--addtodb")) return true;
        if ("ImageUpscaler.java".equals(program) && argv != null && argv.contains("--addtodb")) return true;
        if ("Midi2Wav.java".equals(program) && argv != null && argv.contains("--addtodb")) return true;
        // SogniVideo: only its joined video (Join with this video) is kept; a clip alone has nothing to store.
        if ("SogniVideo.java".equals(program)) for (JavaRun.FileOut f : result.files) if (f.name != null && f.name.toLowerCase().matches(".+-merged(\\(\\d+\\))?\\.mp4")) return true;
        return false;
    }

    /** Stores each sheet the run saved; returns a line for the log, or "" when it saved none. */
    static String keep(File dir, JavaRun.Result result, List<String> argv) {
        if (dir == null || result == null || result.files == null) return "";
        StringBuilder note = new StringBuilder();
        for (JavaRun.FileOut f : result.files) {
            if (f.name == null || !f.name.toLowerCase().endsWith(".prompt") || f.bytes == null) continue;
            PromptRun.Sheet sheet = PromptRun.parse(new String(f.bytes, java.nio.charset.StandardCharsets.UTF_8));
            if (sheet == null || sheet.name.trim().length() == 0) continue;
            // A failed run's sheet (no result file) is not stored.
            if (PromptSave.failed(result, sheet)) {
                note.append(note.length() > 0 ? "\n" : "").append("Prompt library: ").append(sheet.name.trim()).append(" not saved (the run made no result file)");
                continue;
            }
            try {
                note.append(note.length() > 0 ? "\n" : "").append(store(PromptVault.open(dir), sheet, result, argv));
            } catch (Exception ex) {
                note.append(note.length() > 0 ? "\n" : "").append("Prompt library: could not store ").append(f.name)
                    .append(ex.getMessage() == null ? "" : " (" + ex.getMessage() + ")");
            }
        }
        return note.toString();
    }

    static String store(PromptVault vault, PromptRun.Sheet sheet, JavaRun.Result result, List<String> argv) throws Exception {
        String catName = sheet.category.trim().length() == 0 ? "General" : sheet.category.trim();
        long catId = 0;
        for (PromptVault.Category c : vault.categories()) {
            if (c.name != null && c.name.trim().equalsIgnoreCase(catName)) {
                catId = c.id;
                break;
            }
        }
        if (catId == 0) catId = vault.addCategory(catName);
        return store(vault, sheet, result, argv, catId, catName);
    }

    /** Stores the sheet in category `catId` (`catName` for the log line), with its description. */
    static String store(PromptVault vault, PromptRun.Sheet sheet, JavaRun.Result result, List<String> argv, long catId, String catName) throws Exception {
        long promptId = 0;
        for (PromptVault.Prompt p : vault.prompts(catId)) {
            if (p.title != null && p.title.trim().equalsIgnoreCase(sheet.name.trim())) promptId = p.id;
        }
        boolean added = promptId == 0;
        if (added) promptId = vault.addPrompt(catId, sheet.name.trim());
        StringBuilder byName = new StringBuilder();
        byte[] ref1 = input(sheet.ref1, argv, byName);
        byte[] ref2 = input(sheet.ref2, argv, byName);
        byte[] made = null;
        if (sheet.result.length() > 0) {
            for (JavaRun.FileOut f : result.files) if (sheet.result.equals(f.name)) made = f.bytes;
            if (made != null && made.length > MAX_BYTES) {
                byName.append(byName.length() > 0 ? ", " : "").append(sheet.result);
                made = null;
            }
        }
        vault.addVersion(promptId, sheet.name.trim(), sheet.description == null ? "" : sheet.description.trim(), sheet.body, sheet.model, sheet.ref1, ref1, sheet.ref2, ref2,
            sheet.result, made, sheet.type, sheet.resultText);
        StringBuilder sb = new StringBuilder("Prompt library: ").append(sheet.name.trim()).append(" (").append(catName).append(added ? ", new" : ", new version").append(')');
        if (ref1 != null) sb.append(", reference ").append(sheet.ref1);
        if (ref2 != null) sb.append(", ").append(sheet.ref2);
        if (made != null) sb.append(", result ").append(sheet.result);
        if (byName.length() > 0) sb.append(" (by name only, over 128 MB or not found: ").append(byName).append(')');
        return sb.toString();
    }

    /**
     * A MidiDrumGen run's MIDI into the prompt library (Drum Midi Settings: Save MidiDrumGen output
     * file into DB): a new version of the prompt "MidiDrumGen" in Music, the arguments it ran with as
     * its text, the MIDI as result file and the run's "Wrote ..." line as result text. Returns a line
     * for the log, or "" when the run made no MIDI or saved it with a prompt sheet already.
     */
    static String keepMidiDrumGen(File dir, JavaRun.Result result, List<String> argv) {
        return keepOutput(dir, result, argv, "MidiDrumGen", false);
    }

    /**
     * SogniMusic's track into the prompt library (Drum Midi Settings: Save SogniMusic output file
     * into DB), as MidiDrumGen's MIDI goes: a new version of the prompt "SogniMusic" in Music, its
     * arguments as text, the track as result file (by name only over 128 MB), and the run's "Wrote"
     * and "Workflow:" lines as result text (the workflow id fetches the track again).
     */
    static String keepSogniMusic(File dir, JavaRun.Result result, List<String> argv) {
        return keepOutput(dir, result, argv, "SogniMusic", true);
    }

    /**
     * SogniVideo's joined clip (--join: <clip name>-merged.mp4) into the prompt library on its own,
     * as a result file. Returns a line for the log, or "" when the run joined nothing.
     */
    static String keepMerged(File dir, JavaRun.Result result) {
        if (dir == null || result == null || result.files == null || result.code != 0) return "";
        StringBuilder note = new StringBuilder();
        for (JavaRun.FileOut f : result.files) {
            String low = f.name == null ? "" : f.name.toLowerCase();
            if (!low.matches(".+-merged(\\(\\d+\\))?\\.mp4") || f.bytes == null || f.bytes.length == 0) continue;
            note.append(note.length() > 0 ? "\n" : "");
            if (f.bytes.length > MAX_BYTES) {
                note.append("Prompt library: ").append(f.name).append(" is over 128 MB, so it is not kept there");
                continue;
            }
            try {
                PromptVault.open(dir).addLibraryFile(f.name, f.bytes, "SogniVideo", 3);
                note.append("Prompt library: ").append(f.name).append(" (result file)");
            } catch (Exception ex) {
                note.append("Prompt library: could not store ").append(f.name).append(ex.getMessage() == null ? "" : " (" + ex.getMessage() + ")");
            }
        }
        return note.toString();
    }

    /**
     * JoinVideo with --addtodb: the joined video into the prompt library on its own, as a result
     * file. Returns a line for the log, or "" without --addtodb or a joined video.
     */
    static String keepJoined(File dir, JavaRun.Result result, List<String> argv) {
        if (dir == null || result == null || result.files == null || result.code != 0 || argv == null || !argv.contains("--addtodb")) return "";
        StringBuilder note = new StringBuilder();
        for (JavaRun.FileOut f : result.files) {
            String low = f.name == null ? "" : f.name.toLowerCase();
            if (!low.matches(".+\\.(mp4|m4v|mov)") || f.bytes == null || f.bytes.length == 0) continue;
            note.append(note.length() > 0 ? "\n" : "");
            if (f.bytes.length > MAX_BYTES) {
                note.append("Prompt library: ").append(f.name).append(" is over 128 MB, so it is not kept there");
                continue;
            }
            try {
                PromptVault.open(dir).addLibraryFile(f.name, f.bytes, "JoinVideo", 3);
                note.append("Prompt library: ").append(f.name).append(" (result file)");
            } catch (Exception ex) {
                note.append("Prompt library: could not store ").append(f.name).append(ex.getMessage() == null ? "" : " (" + ex.getMessage() + ")");
            }
        }
        return note.toString();
    }

    /**
     * ImageUpscaler with --addtodb: the picture it made into the prompt library on its own, as a
     * Reference file (Ref files, Browse DB). Returns a line for the log, or "".
     */
    static String keepUpscaled(File dir, JavaRun.Result result, List<String> argv) {
        if (dir == null || argv == null || !argv.contains("--addtodb")) return "";
        JavaRun.FileOut f = made(result);
        if (f == null) return "";
        if (f.bytes.length > MAX_BYTES) return "Prompt library: " + f.name + " is over 128 MB, so it is not kept there";
        try {
            PromptVault.open(dir).addLibraryFile(f.name, f.bytes, "ImageUpscaler", 1);
            return "Prompt library: " + f.name + " (reference file)";
        } catch (Exception ex) {
            return "Prompt library: could not store " + f.name + (ex.getMessage() == null ? "" : " (" + ex.getMessage() + ")");
        }
    }

    /** The file a successful run names on its "Succeeded: <file>" line, among the files it made; null if none. */
    static JavaRun.FileOut made(JavaRun.Result result) {
        if (result == null || result.files == null || result.code != 0 || result.log == null) return null;
        String name = null;
        for (String line : result.log.split("\n")) {
            String t = line.trim();
            if (t.startsWith("Succeeded: ")) name = t.substring(11).trim();
        }
        if (name == null) return null;
        for (JavaRun.FileOut f : result.files) if (name.equals(f.name) && f.bytes != null && f.bytes.length > 0) return f;
        return null;
    }

    /** A program's output file (a MIDI, or with `audio` a sound file) as a new version of the prompt named for the program. */
    static String keepOutput(File dir, JavaRun.Result result, List<String> argv, String program, boolean audio) {
        if (dir == null || result == null || result.files == null || result.code != 0) return "";
        JavaRun.FileOut midi = null;
        for (JavaRun.FileOut f : result.files) {
            String low = f.name == null ? "" : f.name.toLowerCase();
            if (f.bytes == null || f.bytes.length < 4) continue;
            if (audio ? low.matches(".+\\.(mp3|wav|wave|flac|m4a|ogg|aac)")
                : (low.endsWith(".mid") || low.endsWith(".midi")) && f.bytes[0] == 'M' && f.bytes[1] == 'T') midi = f;
        }
        if (midi == null) return "";
        // A run with --saveprompt keeps its MIDI with its sheet (keep): it is not stored a second time.
        for (JavaRun.FileOut f : result.files) {
            if (f.name == null || !f.name.toLowerCase().endsWith(".prompt") || f.bytes == null) continue;
            PromptRun.Sheet sheet = PromptRun.parse(new String(f.bytes, java.nio.charset.StandardCharsets.UTF_8));
            if (sheet != null && midi.name.equals(sheet.result)) return "";
        }
        StringBuilder args = new StringBuilder(program);
        if (argv != null) {
            for (String a : argv) {
                // Paths by their names; arguments with spaces in quotes, as typed.
                String shown = a != null && a.indexOf('/') >= 0 ? new File(a).getName() : a == null ? "" : a;
                args.append(' ').append(JavaRun.quoteArg(shown));
            }
        }
        String wrote = "";
        String workflow = "";
        for (String line : (result.log == null ? "" : result.log).split("\n")) {
            if (line.trim().startsWith("Wrote ")) wrote = line.trim();
            if (line.trim().startsWith("Workflow: ")) workflow = line.trim();
        }
        if (workflow.length() > 0) wrote = wrote.length() > 0 ? wrote + "\n" + workflow : workflow;
        // The library keeps files of up to 128 MB: a longer track is kept by name only.
        byte[] kept = midi.bytes.length > MAX_BYTES ? null : midi.bytes;
        try {
            PromptVault vault = PromptVault.open(dir);
            long catId = 0;
            for (PromptVault.Category c : vault.categories()) if (c.name != null && c.name.trim().equalsIgnoreCase("Music")) catId = c.id;
            if (catId == 0) catId = vault.addCategory("Music");
            long promptId = 0;
            for (PromptVault.Prompt p : vault.prompts(catId)) if (program.equalsIgnoreCase(p.title == null ? "" : p.title.trim())) promptId = p.id;
            if (promptId == 0) promptId = vault.addPrompt(catId, program);
            vault.addVersion(promptId, program, "", args.toString(), "", "", null, "", null, midi.name, kept, "", wrote);
            return "Prompt library: " + program + " (Music), result " + midi.name + (kept == null ? " (by name only, over 128 MB)" : "");
        } catch (Exception ex) {
            return "Prompt library: could not store " + midi.name + (ex.getMessage() == null ? "" : " (" + ex.getMessage() + ")");
        }
    }

    /** The bytes of the run's input called `name` (a --image picture), or null after noting why. */
    private static byte[] input(String name, List<String> argv, StringBuilder byName) {
        if (name == null || name.trim().length() == 0) return null;
        if (argv != null) {
            for (String a : argv) {
                File f = new File(a == null ? "" : a);
                if (!f.isFile() || !f.getName().equals(name.trim())) continue;
                if (f.length() > MAX_BYTES) break;
                try {
                    // No java.nio.file before Android 8.
                    java.io.FileInputStream in = new java.io.FileInputStream(f);
                    try {
                        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                        byte[] buf = new byte[65536];
                        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                        return out.toByteArray();
                    } finally {
                        in.close();
                    }
                } catch (Exception ex) {
                    break;
                }
            }
        }
        byName.append(byName.length() > 0 ? ", " : "").append(name.trim());
        return null;
    }
}
