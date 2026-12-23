package pulsekit;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static pulsekit.MainActivity.*;

/** Saving and restoring learned patterns, Fillerns, kit and session state. */
final class Persistence {
    final MainActivity app;

    Persistence(MainActivity app) {
        this.app = app;
    }

    File learnedFile() {
        return new File(app.getFilesDir(), "learned.json");
    }

    File kitFile() {
        return new File(app.getFilesDir(), "kit.sf2");
    }

    void persistLearned() {
        // (A window gone: its library let go on closing, nothing of it written over the one the window made again keeps.)
        if (app.isDestroyed()) return;
        // (Not read yet: read first, so what is written has all of it.)
        this.ensureLearned();
        try {
            String string = "{\"learned\":" + Engine.learnedJson(app.learned) + ",\"learnedFills\":" + Engine.learnedFillsJson(app.learnedFills) + ",\"variatedFills\":" + Engine.learnedFillsJson(app.variatedFills) + ",\"variatedPatterns\":" + Engine.learnedJson(app.variatedPatterns) + ",\"fillernPairs\":" + this.fillernPairJson() + ",\"fillernPicked\":" + this.fillernPickedJson() + ",\"fillernModes\":" + this.fillernModesJson() + ",\"importedSongs\":" + Engine.importedSongsJson(app.importedSongs) + "}";
            FileOutputStream fileOutputStream = new FileOutputStream(this.learnedFile());
            fileOutputStream.write(string.getBytes(StandardCharsets.UTF_8));
            fileOutputStream.close();
        }
        catch (Exception exception) {
            // empty catch block
        }

        app.fileSets.persistFsetInfo();
    }

    String fillernPairJson() {
        StringBuilder stringBuilder = new StringBuilder("[");
        int n = 0;
        for (Map.Entry<String, String> entry : app.fillernPairs.entrySet()) {
            if (n++ > 0) {
                stringBuilder.append(',');
            }
            stringBuilder.append(Engine.quote(entry.getKey() + "=" + entry.getValue()));
        }
        stringBuilder.append(']');
        return stringBuilder.toString();
    }

    String fillernPickedJson() {
        StringBuilder sb = new StringBuilder("[");
        int n = 0;
        for (String key : app.fillernPicked) {
            if (n++ > 0) sb.append(',');
            sb.append(Engine.quote(key));
        }
        return sb.append(']').toString();
    }

    String fillernModesJson() {
        StringBuilder sb = new StringBuilder("[");
        int n = 0;
        for (Map.Entry<String, String> entry : app.fillernModes.entrySet()) {
            if (n++ > 0) sb.append(',');
            sb.append(Engine.quote(entry.getKey() + "=" + entry.getValue()));
        }
        return sb.append(']').toString();
    }

    void loadFillernModes(String string) {
        app.fillernModes.clear();
        int n = string.indexOf("\"fillernModes\"");
        if (n < 0) return;
        int n2 = string.indexOf('[', n);
        int n3 = n2 < 0 ? -1 : string.indexOf(']', n2);
        if (n2 < 0 || n3 < 0) return;
        Matcher matcher = Pattern.compile("\"((?:\\\\.|[^\"])*)\"").matcher(string.substring(n2 + 1, n3));
        while (matcher.find()) {
            String row = matcher.group(1);
            int eq = row.indexOf('=');
            if (eq > 0) app.fillernModes.put(row.substring(0, eq), Engine.fillernMode(row.substring(eq + 1)));
        }
    }

    void loadFillernPicked(String string) {
        app.fillernPicked.clear();
        int n = string.indexOf("\"fillernPicked\"");
        if (n < 0) return;
        int n2 = string.indexOf('[', n);
        int n3 = n2 < 0 ? -1 : string.indexOf(']', n2);
        if (n2 < 0 || n3 < 0) return;
        Matcher matcher = Pattern.compile("\"((?:\\\\.|[^\"])*)\"").matcher(string.substring(n2 + 1, n3));
        while (matcher.find()) app.fillernPicked.add(matcher.group(1).replace("\\\"", "\""));
    }

    void loadFillernPairs(String string) {
        this.loadFillernPicked(string);
        this.loadFillernModes(string);
        app.fillernPairs.clear();
        int n = string.indexOf("\"fillernPairs\"");
        if (n < 0) {
            return;
        }
        int n2 = string.indexOf(91, n);
        int n3 = string.indexOf(93, n2);
        if (n2 < 0 || n3 < 0) {
            return;
        }
        String string2 = string.substring(n2 + 1, n3).trim();
        if (string2.isEmpty()) {
            return;
        }
        Matcher matcher = Pattern.compile("\"((?:\\\\.|[^\"])*)\"").matcher(string2);
        while (matcher.find()) {
            String string3 = matcher.group(1).replace("\\\"", "\"");
            int n4 = string3.indexOf(61);
            if (n4 <= 0) continue;
            app.fillernPairs.put(string3.substring(0, n4), string3.substring(n4 + 1));
        }
    }

    void persistSf2(byte[] byArray) {
        if (byArray == null || byArray.length < 16) {
            return;
        }
        try {
            FileOutputStream fileOutputStream = new FileOutputStream(this.kitFile());
            fileOutputStream.write(byArray);
            fileOutputStream.close();
        }
        catch (Exception exception) {
            // empty catch block
        }
    }

    /** The learned grooves and fills as read last: {the file's path, size and time, grooves, fills} (one copy for every window). */
    static volatile Object[] LEARNED_KEPT;

    /** Whether the drum library (learned grooves, fills, file sets) is read in this window. */
    boolean learnedLoaded;

    /**
     * The drum library read the first time it is needed (a drum tab shown, something of it saved), not when the window is made:
     * Sogni's programs never use it, and a window made again during a long batch read it all, the screen busy for seconds and
     * Pulsekit out of memory. Anything put in the lists before it was read is kept.
     */
    /** The window built (its file set pane wired): the library can be read from now on. */
    boolean ready;

    void ensureLearned() {
        if (this.learnedLoaded || !this.ready) return;
        this.learnedLoaded = true;
        java.util.List<Engine.Learned> pre = new java.util.ArrayList<Engine.Learned>(app.learned);
        java.util.List<Engine.LearnedFill> preFills = new java.util.ArrayList<Engine.LearnedFill>(app.learnedFills);
        app.fileSets.loadPersistedFsetInfo();
        this.restoreSession();
        for (Engine.Learned l : pre) {
            boolean there = false;
            for (Engine.Learned x : app.learned) there |= x.id != null && x.id.equals(l.id);
            if (!there) app.learned.add(l);
        }
        for (Engine.LearnedFill l : preFills) if (!app.learnedFills.contains(l)) app.learnedFills.add(l);
    }

    void restoreSession() {
        int n;
        FileInputStream fileInputStream;
        byte[] byArray;
        File file;
        try {
            file = this.learnedFile();
            if (file.isFile() && file.length() > 8L) {
                byArray = new byte[(int)file.length()];
                fileInputStream = new FileInputStream(file);
                n = fileInputStream.read(byArray);
                fileInputStream.close();
                if (n > 0) {
                    // The file's text made once (it was made again for each list: five copies of a large file at once, and a
                    // window made again during a long batch ran Pulsekit out of memory there).
                    final String json = new String(byArray, 0, n, StandardCharsets.UTF_8);
                    byArray = null;
                    // The learned grooves and fills read once while the file is the same: a window made again takes them as read.
                    String key = file.getAbsolutePath() + "|" + file.length() + "|" + file.lastModified();
                    Object[] kept = LEARNED_KEPT;
                    @SuppressWarnings("unchecked")
                    List<Engine.Learned> grooves = kept != null && key.equals(kept[0]) ? (List<Engine.Learned>) kept[1] : null;
                    @SuppressWarnings("unchecked")
                    List<Engine.LearnedFill> fills = kept != null && key.equals(kept[0]) ? (List<Engine.LearnedFill>) kept[2] : null;
                    if (grooves == null || fills == null) {
                        grooves = Engine.parseLearnedJson(json);
                        fills = Engine.parseLearnedFillsJson(json);
                        LEARNED_KEPT = new Object[] {key, grooves, fills};
                    }
                    // The lists are built once, after all the learned grooves and fills are in (not for each).
                    app.importLibrary.restoring = true;
                    app.learned.clear();
                    app.learned.addAll(grooves);
                    for (Engine.Learned object : app.learned) {
                        app.styles.put(object.id, new Engine.Style(object.id, object.name, object.bpm, Engine.rowsFromCells(object.cells)));
                        app.importLibrary.addLearnedChip(object);
                    }
                    app.learnedFills.clear();
                    app.learnedFills.addAll(fills);
                    for (Engine.LearnedFill learnedFill : app.learnedFills) {
                        app.importLibrary.addLearnedFillChip(learnedFill);
                    }
                    app.importLibrary.restoring = false;
                    app.importLibrary.rebuildImported();
                    app.importLibrary.rebuildImportedFills();
                    app.variatedFills.clear();
                    app.variatedFills.addAll(Engine.parseVariatedFillsJson(json));
                    for (Engine.LearnedFill learnedFill : app.variatedFills) {
                        app.styleLibrary.addVariatedFillChip(learnedFill);
                    }
                    app.variatedPatterns.clear();
                    app.variatedPatterns.addAll(Engine.parseVariatedPatternsJson(json));
                    for (Engine.Learned learned : app.variatedPatterns) {
                        app.styles.put(learned.id, new Engine.Style(learned.id, learned.name, learned.bpm, Engine.rowsFromCells(learned.cells)));
                        app.styleLibrary.addVariatedPatternChip(learned);
                    }
                    this.loadFillernPairs(json);
                    List<Engine.ImportedSong> list = Engine.decodeImportedSongs(json);
                    if (!list.isEmpty()) {
                        app.importedSongs.clear();
                        app.importedSongs.addAll((Collection<Engine.ImportedSong>)list);
                        app.importedSongId = ((Engine.ImportedSong)list.get((int)0)).id;
                    }
                }
            }
        }
        catch (Exception exception) {
            // (a broken learned file: the lists still follow what was read)
            if (app.importLibrary.restoring) {
                app.importLibrary.restoring = false;
                app.importLibrary.rebuildImported();
                app.importLibrary.rebuildImportedFills();
            }
        }
    }

    /** The kit's sounds (PyJav's MIDI ready plays with them too): read when the window is made. */
    void restoreKit() {
        int n;
        FileInputStream fileInputStream;
        byte[] byArray;
        File file;
        try {
            file = this.kitFile();
            if (file.isFile() && file.length() > 64L) {
                byArray = new byte[(int)file.length()];
                fileInputStream = new FileInputStream(file);
                n = fileInputStream.read(byArray);
                fileInputStream.close();
                if (n > 0) {
                    app.playback.applySf2(AudioIo.parseSf2(n == byArray.length ? byArray : Arrays.copyOf(byArray, n)));
                }
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
    }

    String jsonStr(String string, String string2) {
        int n = string.indexOf(string2);
        if (n < 0) {
            return null;
        }
        int n2 = string.indexOf(58, n);
        if (n2 < 0) {
            return null;
        }
        int n3 = string.indexOf(34, n2 + 1);
        if (n3 < 0) {
            return null;
        }
        int n4 = string.indexOf(34, n3 + 1);
        if (n4 < 0) {
            return null;
        }
        return string.substring(n3 + 1, n4);
    }

    int jsonInt(String string, String string2, int n) {
        int n2;
        int n3;
        int n4 = string.indexOf(string2);
        if (n4 < 0) {
            return n;
        }
        int n5 = string.indexOf(58, n4);
        if (n5 < 0) {
            return n;
        }
        for (n3 = n5 + 1; n3 < string.length() && string.charAt(n3) == ' '; ++n3) {
        }
        for (n2 = n3; n2 < string.length() && "-0123456789".indexOf(string.charAt(n2)) >= 0; ++n2) {
        }
        try {
            return Integer.parseInt(string.substring(n3, n2));
        }
        catch (Exception exception) {
            return n;
        }
    }

    double jsonDouble(String string, String string2, double d) {
        int n;
        int n2;
        int n3 = string.indexOf(string2);
        if (n3 < 0) {
            return d;
        }
        int n4 = string.indexOf(58, n3);
        if (n4 < 0) {
            return d;
        }
        for (n2 = n4 + 1; n2 < string.length() && string.charAt(n2) == ' '; ++n2) {
        }
        for (n = n2; n < string.length() && "-0123456789.eE".indexOf(string.charAt(n)) >= 0; ++n) {
        }
        try {
            return Double.parseDouble(string.substring(n2, n));
        }
        catch (Exception exception) {
            return d;
        }
    }

    void copyPattern(String string, String string2, int[][] nArray) {
        int n = string.indexOf(string2);
        if (n < 0) {
            return;
        }
        for (int i = 0; i < Engine.TRACK_ID.length; ++i) {
            String string3 = "\"" + Engine.TRACK_ID[i] + "\"";
            int n2 = string.indexOf(string3, n);
            if (n2 < 0) continue;
            int n3 = string.indexOf(91, n2);
            int n4 = string.indexOf(93, n3);
            if (n3 < 0 || n4 < 0) continue;
            String[] stringArray = string.substring(n3 + 1, n4).split(",");
            for (int j = 0; j < 32 && j < stringArray.length; ++j) {
                try {
                    nArray[i][j] = Integer.parseInt(stringArray[j].trim());
                    continue;
                }
                catch (Exception exception) {
                    // empty catch block
                }
            }
        }
    }


}
