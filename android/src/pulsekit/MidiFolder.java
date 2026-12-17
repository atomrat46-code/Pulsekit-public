package pulsekit;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A folder picked with the system's picker (a content:// tree) given to a program that reads a
 * folder (--dir): Midi2HydroPattern's MIDI files, SplitWav's, CutWav's and Wav2Mp3's WAV files. Its files of
 * that kind, and its subfolders' with --recursive, are copied into PyJav's work folder first, as
 * the program cannot read the picker's folder itself. The program's output goes to the work folder, which PyJav saves to
 * Download.
 */
final class MidiFolder {
    private MidiFolder() {}

    /** Copies of the folder's MIDI files under dest (subfolders kept); how many. */
    static int copy(Context ctx, Uri tree, File dest, boolean recursive) {
        return copy(ctx, tree, dest, recursive, MIDI);
    }

    static final String[] MIDI = {".mid", ".midi"};
    static final String[] WAV = {".wav", ".wave"};

    /** Copies of the folder's files ending in one of `ends` under dest (subfolders kept); how many. */
    static int copy(Context ctx, Uri tree, File dest, boolean recursive, String[] ends) {
        String doc = startDoc(tree);
        return copy(ctx, tree, doc, dest, recursive, 0, ends);
    }

    private static int copy(Context ctx, Uri tree, String doc, File dest, boolean recursive, int depth, String[] ends) {
        int n = 0;
        List<String[]> kids = new ArrayList<String[]>();
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, doc),
                new String[] {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null);
            while (c != null && c.moveToNext()) kids.add(new String[] {c.getString(0), c.getString(1), c.getString(2)});
        } catch (Exception ex) {
            return 0;
        } finally {
            if (c != null) c.close();
        }
        for (String[] k : kids) {
            String name = k[1] == null ? "" : k[1];
            if (DocumentsContract.Document.MIME_TYPE_DIR.equals(k[2])) {
                if (recursive && depth < 8 && !name.startsWith(".")) n += copy(ctx, tree, k[0], new File(dest, safe(name)), true, depth + 1, ends);
                continue;
            }
            String low = name.toLowerCase(Locale.ROOT);
            boolean wanted = false;
            for (String e : ends) if (low.endsWith(e)) wanted = true;
            if (!wanted) continue;
            try {
                dest.mkdirs();
                InputStream in = ctx.getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, k[0]));
                if (in == null) continue;
                FileOutputStream out = new FileOutputStream(new File(dest, safe(name)));
                try {
                    byte[] b = new byte[8192];
                    for (int r; (r = in.read(b)) > 0; ) out.write(b, 0, r);
                } finally {
                    out.close();
                    in.close();
                }
                n++;
            } catch (Exception ignored) {
                // left out; the others are converted
            }
        }
        return n;
    }

    /**
     * SogniChat --input_dir with a picked folder: its files SogniChat reads (ChatFolder.KINDS; not its
     * subfolders'), the first --max_files by name, copied into the work folder (SogniChat cannot read the
     * picker's folder). --output_dir stays as it is: the app saves the answers there after the run.
     */
    static List<String> forSogniChat(Context ctx, List<String> argv, File work, StringBuilder note) {
        if (argv == null) return null;
        int at = argv.indexOf("--input_dir");
        if (at < 0 || at + 1 >= argv.size() || !argv.get(at + 1).startsWith("content://")) return argv;
        List<String> out = new ArrayList<String>(argv);
        String v = out.get(at + 1);
        Uri tree = Uri.parse(v);
        File dest = new File(work, "chat-folder");
        deleteAll(dest);
        List<String[]> kids = new ArrayList<String[]>();
        // Include subfolders: their files too, copied side by side as "sub - name" (SogniChat reads one folder).
        boolean deepChat = argv.contains("--subfolders");
        List<String[]> found = new ArrayList<String[]>();
        if (!listKids(ctx, ChatFolder::kind, tree, startDoc(tree), "", deepChat, found, 0)) note.append("Could not read ").append(MediaDir.label(v));
        for (String[] k : found) kids.add(new String[] {k[0], k[1].replace("/", " - "), k[1].substring(k[1].lastIndexOf('/') + 1)});
        // Copies ("Image1 (1).png" beside "Image1.png", "Image1(1)(1).png"...): not copied, not asked about.
        java.util.List<String> kidNames = new java.util.ArrayList<String>();
        for (String[] k : kids) kidNames.add(k[1]);
        java.util.Map<String, Long> kidSizes = new java.util.HashMap<String, Long>();
        for (String[] k : found) if (k.length > 2 && k[2] != null) kidSizes.put(k[1].replace("/", " - "), Long.valueOf(k[2]));
        java.util.Set<String> copyNames = new java.util.HashSet<String>(argv.contains(ChatFolder.STRICT) ? ChatFolder.copies(kidNames, kidSizes) : new java.util.ArrayList<String>());
        if (!copyNames.isEmpty()) {
            java.util.List<String[]> fewer = new java.util.ArrayList<String[]>();
            for (String[] k : kids) if (!copyNames.contains(k[1])) fewer.add(k);
            kids = fewer;
            note.append(note.length() > 0 ? "; " : "").append(copyNames.size()).append(copyNames.size() == 1 ? " copy" : " copies").append(" left out (\"name (1)\", \"name (2)\"... of a file there)");
        }
        java.util.Collections.sort(kids, (a, b) -> {
            int d = a[1].compareToIgnoreCase(b[1]);
            return d != 0 ? d : a[1].compareTo(b[1]);
        });
        // Skip already processed: the files answered in earlier runs on this folder not copied (before Max files).
        int skipped = 0;
        if (argv.contains("--skip_done")) {
            java.util.Set<String> done = ChatFolder.done(v);
            List<String[]> fresh = new ArrayList<String[]>();
            for (String[] k : kids) if (!done.contains(k[1])) fresh.add(k);
            skipped = kids.size() - fresh.size();
            kids = fresh;
        }
        int max = ChatFolder.max(argv), n = 0, direct = 0;
        dest.mkdirs();
        // Each file SogniChat is to read: where it is, when Pulsekit can read it there (pictures, videos and sound
        // with the media permission), else a copy (only the files asked about, at most Max files).
        List<File> given = new ArrayList<File>();
        for (int i = 0; i < kids.size() && i < max; i++) {
            File real = realFile(kids.get(i)[0]);
            if (real != null && real.getName().equals(kids.get(i)[2]) && real.isFile() && real.canRead() && real.length() > 0) {
                given.add(real);
                n++;
                direct++;
                continue;
            }
            try {
                InputStream in = ctx.getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, kids.get(i)[0]));
                if (in == null) continue;
                File to = new File(dest, safe(kids.get(i)[1]));
                FileOutputStream o = new FileOutputStream(to);
                try {
                    byte[] b = new byte[8192];
                    for (int r; (r = in.read(b)) > 0; ) o.write(b, 0, r);
                } finally {
                    o.close();
                    in.close();
                }
                given.add(to);
                n++;
            } catch (Exception ignored) {
                // left out; the others are asked about
            }
        }
        if (note.length() > 0) note.append("; ");
        note.append(n).append(n == 1 ? " file" : " files").append(" from ").append(MediaDir.label(v))
            .append(direct == n ? " (read where they are)" : direct > 0 ? " (" + direct + " read where they are, " + (n - direct) + " copied)" : " (copied)")
            .append(direct < n && ctx instanceof MainActivity && !MediaBrowser.mediaAllowed((MainActivity) ctx) ? " (Pulsekit may not read pictures and videos where they are: allow Photos and videos in its app settings)" : "")
            .append(kids.size() > max ? " (the first " + max + " of " + kids.size() + " by name: Max files)" : "")
            .append(skipped > 0 ? "; " + skipped + " answered before left out (Skip already processed)" : "");
        // Given one by one (SogniChat does not list the folder): videos as their first frames.
        List<String> notes = new ArrayList<String>();
        List<File> asked = FirstFrames.replaced(given, notes);
        for (String x : notes) note.append("; ").append(x.replaceFirst("^Note: ", ""));
        out.add("--listed");
        for (File f : asked) {
            out.add("--dir_file");
            out.add(f.getAbsolutePath());
        }
        out.set(at + 1, dest.getAbsolutePath());
        // The list of answered files is kept by the picked folder's address, not its copy's path.
        out.add("--done_key");
        out.add(v);
        // (Copied as Skip already processed leaves them: not filtered again.)
        out.remove("--skip_done");
        return out;
    }

    /**
     * An input folder picked with the system's picker (FolderRuns: SogniPedit's pictures, SogniPadd's text
     * files): its files the program takes (not its subfolders') copied into `dest` (emptied first). How many.
     */
    static int copyFor(Context ctx, String program, Uri tree, File dest) {
        return copyFor(ctx, program, tree, dest, false);
    }

    /** As above; `deep` (Include subfolders): its subfolders' files too, into folders of the same names. */
    static int copyFor(Context ctx, String program, Uri tree, File dest, boolean deep) {
        return copyFor(ctx, program, tree, dest, deep, null, null, null);
    }

    /**
     * As above, only the files the run takes (with the run's arguments `argv`): A to Z by their path in the folder,
     * those done before (Skip already processed, `folder` as given) and copies (Strict duplicate rule) left out,
     * then the first Max files; the others are not copied (a folder of 4500 files for 150 runs took minutes). `note` says so.
     */
    static int copyFor(Context ctx, String program, Uri tree, File dest, boolean deep, List<String> argv, String folder, StringBuilder note) {
        deleteAll(dest);
        dest.mkdirs();
        int n = 0;
        List<String[]> kids = new ArrayList<String[]>();
        if (!listKids(ctx, program, tree, startDoc(tree), "", deep, kids, 0)) return 0;
        if (argv != null) {
            int listed = kids.size();
            java.util.Collections.sort(kids, (a, b) -> {
                int d = a[1].compareToIgnoreCase(b[1]);
                return d != 0 ? d : a[1].compareTo(b[1]);
            });
            int copies = 0, done = 0;
            if (argv.contains(ChatFolder.STRICT)) {
                List<String> names = new ArrayList<String>();
                java.util.Map<String, Long> sizes = new java.util.HashMap<String, Long>();
                for (String[] k : kids) {
                    names.add(k[1]);
                    if (k.length > 2 && k[2] != null) sizes.put(k[1], Long.valueOf(k[2]));
                }
                java.util.Set<String> dup = new java.util.HashSet<String>(ChatFolder.copies(names, sizes));
                List<String[]> fewer = new ArrayList<String[]>();
                for (String[] k : kids) if (!dup.contains(k[1])) fewer.add(k);
                copies = kids.size() - fewer.size();
                kids = fewer;
            }
            if (argv.contains("--skip_done") && folder != null) {
                java.util.Set<String> seen = ChatFolder.done(FolderRuns.doneKey(program, folder));
                List<String[]> fresh = new ArrayList<String[]>();
                for (String[] k : kids) if (!seen.contains(k[1])) fresh.add(k);
                done = kids.size() - fresh.size();
                kids = fresh;
            }
            int max = ChatFolder.max(argv);
            int left = Math.max(0, kids.size() - max);
            if (kids.size() > max) kids = new ArrayList<String[]>(kids.subList(0, max));
            if (note != null) note.append(listed).append(listed == 1 ? " file" : " files").append(" in the folder")
                .append(done > 0 ? "; " + done + " done before left out" : "").append(copies > 0 ? "; " + copies + (copies == 1 ? " copy" : " copies") + " left out" : "")
                .append(left > 0 ? "; the first " + max + " copied (Max files), " + left + " left for later runs" : "");
        }
        for (String[] k : kids) {
            try {
                InputStream in = ctx.getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, k[0]));
                if (in == null) continue;
                File to = new File(dest, k[1]);
                if (to.getParentFile() != null) to.getParentFile().mkdirs();
                FileOutputStream o = new FileOutputStream(to);
                try {
                    byte[] b = new byte[8192];
                    for (int r; (r = in.read(b)) > 0; ) o.write(b, 0, r);
                } finally {
                    o.close();
                    in.close();
                }
                n++;
            } catch (Exception ignored) {
                // left out
            }
        }
        return n;
    }

    /** The picked folder's files the program takes ({document id, path under the folder}), its subfolders' too when `deep`. */
    static boolean listKids(Context ctx, String program, Uri tree, String docId, String under, boolean deep, List<String[]> kids, int depth) {
        return listKids(ctx, n -> FolderRuns.kind(program, n), tree, docId, under, deep, kids, depth);
    }

    static boolean listKids(Context ctx, java.util.function.Predicate<String> takes, Uri tree, String docId, String under, boolean deep, List<String[]> kids, int depth) {
        Cursor c = null;
        List<String[]> dirs = new ArrayList<String[]>();
        try {
            c = ctx.getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId),
                new String[] {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE}, null, null, null);
            while (c != null && c.moveToNext()) {
                String name = c.getString(1) == null ? "" : c.getString(1);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))) {
                    if (deep && depth < 8 && !name.startsWith(".")) dirs.add(new String[] {c.getString(0), name});
                } else if (takes.test(name)) {
                    // (Its size too: a "name (1)" is a copy only when it is the size of the one it copies.)
                    String size = null;
                    try {
                        size = c.isNull(3) ? null : String.valueOf(c.getLong(3));
                    } catch (Exception ignored) {
                    }
                    kids.add(new String[] {c.getString(0), under + safe(name), size});
                }
            }
        } catch (Exception ex) {
            return depth > 0;
        } finally {
            if (c != null) c.close();
        }
        for (String[] d : dirs) listKids(ctx, takes, tree, d[0], under + safe(d[1]) + "/", true, kids, depth + 1);
        return true;
    }

    /**
     * A picked file's own place ("primary:Pictures/a.jpg" is /storage/emulated/0/Pictures/a.jpg, "1A2B-3C4D:x.png" a card's,
     * "raw:/storage/..." as it is), or null when its document id names none (then it is copied).
     */
    static File realFile(String docId) {
        if (docId == null) return null;
        if (docId.startsWith("raw:")) return new File(docId.substring(4));
        int colon = docId.indexOf(':');
        if (colon <= 0) return null;
        String vol = docId.substring(0, colon), rest = docId.substring(colon + 1);
        if (rest.isEmpty() || rest.startsWith("/") && !"primary".equalsIgnoreCase(vol)) return null;
        if (!"primary".equalsIgnoreCase(vol) && !vol.matches("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}")) return null;
        return new File(("primary".equalsIgnoreCase(vol) ? "/storage/emulated/0" : "/storage/" + vol) + "/" + rest);
    }

    /** Where a folder's address starts: a folder in a picked one (its document's address: Use this folder) or the picked one itself. */
    static String startDoc(Uri u) {
        String p = u.getPath();
        if (p != null && p.contains("/document/")) {
            try {
                return DocumentsContract.getDocumentId(u);
            } catch (Exception ignored) {
                // the picked folder's own
            }
        }
        return DocumentsContract.getTreeDocumentId(u);
    }

    private static String safe(String name) {
        String s = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return s.length() == 0 ? "_" : s;
    }

    /**
     * Midi2HydroPattern's arguments with a picked folder (--dir content://...) as a copy in the
     * folder PyJav keeps for inputs, and its output in the run's work folder (a picked --outdir
     * cannot be written by the program).
     */
    static final String[] AUDIO_ZIPS = {".wav", ".wave", ".mp3", ".zip"};

    /** Whether forProgram copies a picked (content://) folder's files: SogniChat's input folder (done off the screen's thread). */
    static boolean copiesFolder(String program, List<String> argv) {
        if (argv == null || !PictureCopies.wants(program)) return false;
        int at = argv.indexOf("--input_dir");
        return at >= 0 && at + 1 < argv.size() && argv.get(at + 1).startsWith("content://");
    }

    static List<String> forProgram(Context ctx, String program, List<String> argv, File work, StringBuilder note) {
        argv = withPls(ctx, program, argv, work, note);
        if (ProgramFolder.isDrumMidi(program)) return forDrumMidi(ctx, argv, work, note);
        if (PictureCopies.wants(program)) return forSogniChat(ctx, argv, work, note);
        boolean wav = "SplitWav.java".equals(program) || "CutWav.java".equals(program) || "Wav2Mp3.java".equals(program);
        if (!"Midi2HydroPattern.java".equals(program) && !wav || argv == null) return argv;
        List<String> out = new ArrayList<String>(argv);
        boolean recursive = out.contains("--recursive");
        boolean staged = false;
        for (int i = 0; i + 1 < out.size(); i++) {
            String a = out.get(i), v = out.get(i + 1);
            if (a.equals("--dir") && v.startsWith(new File(work, PLS_FILES).getAbsolutePath())) staged = true;
            if (a.equals("--dir") && v.startsWith("content://")) {
                Uri tree = Uri.parse(v);
                File dest = new File(work, wav ? "wav-folder" : "midi-folder");
                deleteAll(dest);
                int n = copy(ctx, tree, dest, recursive, wav ? WAV : MIDI);
                note.append(n).append(wav ? " WAV file" : " MIDI file").append(n == 1 ? "" : "s").append(" from ").append(MediaDir.label(v));
                out.set(i + 1, dest.getAbsolutePath());
                staged = true;
            }
        }
        // Output: the work folder (saved to Download), in place of a picked folder.
        for (int i = 0; i + 1 < out.size(); i++) {
            if (out.get(i).equals("--outdir") && (out.get(i + 1).startsWith("content://") || staged)) {
                out.remove(i + 1);
                out.remove(i);
                i--;
            }
        }
        // "." is the run's own work folder (user.dir while it runs), whose new files PyJav saves.
        if (staged) {
            out.add("--outdir");
            out.add(".");
        }
        return out;
    }

    /**
     * DrumMidi_CRT --dir with a picked folder: its WAV, MP3 and zip files copied into the work folder
     * (DrumMidi cannot read the picker's folder), and --zip's zips kept in Download (--zip_outdir ".":
     * the run's pk-zips, ArtJava.zipsHere) unless a zip folder is given.
     */
    /** The folder DrumMidi --dir ran on last (a picked folder's copy, or the folder given). */
    static volatile File lastDrumDir;

    static List<String> forDrumMidi(Context ctx, List<String> argv, File work, StringBuilder note) {
        if (argv == null) return null;
        int at = argv.indexOf("--dir");
        lastDrumDir = at >= 0 && at + 1 < argv.size() && new File(argv.get(at + 1)).isAbsolute() ? new File(argv.get(at + 1)) : null;
        List<String> out = new ArrayList<String>(argv);
        boolean recursive = out.contains("--recursive");
        boolean dir = false;
        for (int i = 0; i + 1 < out.size(); i++) {
            if (!out.get(i).equals("--dir")) continue;
            dir = true;
            String v = out.get(i + 1);
            if (!v.startsWith("content://")) continue;
            // Named as the picked folder: DrumMidi's zip is <folder>-dm.zip.
            String label = MediaDir.label(v);
            File dest = new File(new File(work, "audio-folder"), safe(label.replaceAll(".*/", "")));
            deleteAll(dest.getParentFile());
            int n = copy(ctx, Uri.parse(v), dest, recursive, AUDIO_ZIPS);
            note.append(n).append(" WAV, MP3 or zip file").append(n == 1 ? "" : "s").append(" from ").append(label);
            out.set(i + 1, dest.getAbsolutePath());
            lastDrumDir = dest;
        }
        if (dir && (out.contains("--zip") || out.contains("--zip_mb")) && !out.contains("--zip_outdir")) {
            out.add("--zip_outdir");
            out.add(".");
        }
        return out;
    }

    static final String PLS_FILES = "pls-files";
    static final List<String> TAKES_PLS = java.util.Arrays.asList("Midi2HydroPattern.java", "SplitWav.java", "CutWav.java", "Wav2Mp3.java",
        "VideoFrames.java", "MidiBatch.java", "JoinVideo.java", "BatchRun.java");

    /**
     * A playlist (.pls) given for a batch program's folder or list (--dir, --list): its files (picker
     * addresses, library files, paths) copied into the work folder's pls-files, and a playlist of the
     * copies given instead, as the program cannot read the picker's or the library's files itself.
     */
    static List<String> withPls(Context ctx, String program, List<String> argv, File work, StringBuilder note) {
        if (argv == null || !TAKES_PLS.contains(program) || !(ctx instanceof MainActivity)) return argv;
        List<String> out = new ArrayList<String>(argv);
        for (int i = 0; i + 1 < out.size(); i++) {
            String a = out.get(i), v = out.get(i + 1);
            if (!(a.equals("--dir") || a.equals("--list")) || !v.toLowerCase(Locale.ROOT).endsWith(Playlist.EXT) || !new File(v).isFile()) continue;
            MainActivity app = (MainActivity) ctx;
            File dest = new File(work, PLS_FILES);
            deleteAll(dest);
            dest.mkdirs();
            Playlist list;
            try {
                list = Playlist.parse(new String(java.nio.file.Files.readAllBytes(new File(v).toPath()), java.nio.charset.StandardCharsets.UTF_8), new File(v).getName());
            } catch (Exception ex) {
                continue;
            }
            PromptVault vault = PlaylistScreen.vault(app);
            Playlist copies = new Playlist(list.name);
            int n = 0;
            for (Playlist.Item it : list.items) {
                byte[] b = PlaylistScreen.bytes(app, it, vault);
                if (b == null) continue;
                n++;
                String name = String.format(Locale.ROOT, "%03d-", n) + safe(Playlist.shortName(it.file));
                try {
                    FileOutputStream w = new FileOutputStream(new File(dest, name));
                    try {
                        w.write(b);
                    } finally {
                        w.close();
                    }
                    copies.items.add(new Playlist.Item(name, it.title));
                } catch (Exception ignored) {
                    n--;
                }
            }
            File pls = new File(dest, "playlist" + Playlist.EXT);
            try {
                FileOutputStream w = new FileOutputStream(pls);
                try {
                    w.write(copies.toPls().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                } finally {
                    w.close();
                }
            } catch (Exception ex) {
                continue;
            }
            if (note.length() > 0) note.append(", ");
            note.append(n).append(n == 1 ? " file" : " files").append(" from the playlist ").append(list.name);
            out.set(i + 1, pls.getAbsolutePath());
        }
        return out;
    }

    private static void deleteAll(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteAll(k);
        f.delete();
    }
}
