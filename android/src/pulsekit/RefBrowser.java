package pulsekit;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * Browse DB on PyJav's Params page (SogniVideo's pictures, SogniChat's --file; DrumMidi's and CompareHits' audio input:
 * sound files only; CompareHits' drums and song: MIDI files only) and the Compare Hits page: the prompt library's reference files, or its result files
 * (a switch at the top), as a grid of previews, as the Prompts page's Ref files and Result files
 * show them. Picking one copies it into PyJav's input folder for the file row (SogniVideo's first
 * or last frame picture: a picture made by a SogniChat tool and kept as a result, say). A file kept
 * in several prompt versions is listed once. A / I / V / S / T under the switch show all files,
 * images, videos, sound files or text files (DbFilter).
 */
final class RefBrowser {
    private RefBrowser() {}

    /** Rename's dialog shown last, for the tests. */
    static AlertDialog lastRename;

    /** A DB file's new name (its ending kept when none is typed), asked first; the grid shown again. */
    static void rename(final Activity activity, final PromptVault vault, final PromptVault.StoredFile file, final Runnable again) {
        final android.widget.EditText field = new android.widget.EditText(activity);
        field.setSingleLine(true);
        field.setText(file.name);
        field.setTag("ref-rename-field");
        int dot = file.name.lastIndexOf('.');
        field.setSelection(0, dot > 0 ? dot : file.name.length());
        lastRename = new AlertDialog.Builder(activity).setTitle("Rename " + file.name).setView(field)
            .setPositiveButton("Rename", (d, w) -> {
                String said;
                try {
                    said = "Renamed " + file.name + " to " + vault.renameFile(file.versionId, file.which, MediaDir.keepEnding(file.name, field.getText().toString()));
                } catch (Exception ex) {
                    said = ex.getMessage() != null ? ex.getMessage() : "Could not rename " + file.name;
                }
                if (activity instanceof MainActivity) ((MainActivity) activity).setNow(said);
                again.run();
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** The library's reference files and result files together: Browse DB is greyed when there are none. */
    static List<PromptVault.StoredFile> files(Activity activity) {
        return allFiles(activity, null);
    }

    /** Only sound files (an audio input: DrumMidi, CompareHits). */
    static final String SOUNDS = "sounds";
    /** Only MIDI files (CompareHits' drums and song). */
    static final String MIDIS = "midis";
    /** Sound files and MIDI files (DrumMidi's input: a MIDI is played with the kit to a WAV). */
    static final String SOUNDS_OR_MIDIS = "sounds-or-midis";
    /** MP4 videos (SogniVideo's Join with this video). */
    static final String VIDEOS = "videos";
    /** Text files (a prompt field's Browse DB: an Answer Prompt 1.txt). */
    static final String TEXTS = "texts";

    /** As above; `only` (SOUNDS or MIDIS) keeps only that kind of file, null keeps all. */
    static List<PromptVault.StoredFile> files(Activity activity, boolean results, String only) {
        List<PromptVault.StoredFile> out = new ArrayList<PromptVault.StoredFile>();
        for (PromptVault.StoredFile f : files(activity, results)) if (fits(f.name, only)) out.add(f);
        return out;
    }

    /** Reference and result files together, only the `only` kind when given. */
    static List<PromptVault.StoredFile> allFiles(Activity activity, String only) {
        List<PromptVault.StoredFile> out = files(activity, false, only);
        out.addAll(files(activity, true, only));
        return out;
    }

    static boolean fits(String name, String only) {
        if (only == null) return true;
        String low = name == null ? "" : name.toLowerCase();
        if (SOUNDS.equals(only)) return low.matches(".+\\.(wav|wave|mp3|flac|m4a|ogg|aac)");
        if (MIDIS.equals(only)) return low.matches(".+\\.(mid|midi|h2song|h2pattern|rpp)");
        if (SOUNDS_OR_MIDIS.equals(only)) return fits(name, SOUNDS) || fits(name, MIDIS);
        if (VIDEOS.equals(only)) return low.matches(".+\\.(mp4|m4v|mov)");
        if (TEXTS.equals(only)) return DbFilter.isText(name);
        return true;
    }

    /**
     * For an audio row a MIDI can stand in for (DrumMidi's input): a sound file fills the row as it
     * is; a MIDI file's drums are played with the kit's current sounds (an imported SoundFont, the
     * active drum set) to <name>-kit.wav beside it, which fills the row. A MIDI with no drums for
     * the kit leaves the row as it was and says so.
     */
    static void useAsAudio(Activity activity, String name, java.io.File file, String[] values, int index, TextView label) {
        if (!fits(name, MIDIS)) {
            values[index] = file.getAbsolutePath();
            label.setText(name + " \u00b7 from DB");
            return;
        }
        java.io.File wav = kitWav(activity, name, file);
        if (wav == null) return;
        values[index] = wav.getAbsolutePath();
        label.setText(name + " \u2192 " + wav.getName() + " (kit sounds)");
    }

    /**
     * A MIDI file's drums played with the kit's current sounds, written as <name>-kit.wav beside
     * it; null after saying why when there are no drums for the kit (or no kit).
     */
    static java.io.File kitWav(Activity activity, String name, java.io.File file) {
        try {
            short[] pcm = null;
            if (activity instanceof MainActivity && ((MainActivity) activity).playback != null) {
                java.io.FileInputStream in = new java.io.FileInputStream(file);
                java.io.ByteArrayOutputStream midi = new java.io.ByteArrayOutputStream();
                try {
                    byte[] buf = new byte[65536];
                    for (int n; (n = in.read(buf)) > 0; ) midi.write(buf, 0, n);
                } finally {
                    in.close();
                }
                pcm = AudioIo.renderMidiDrums(midi.toByteArray(), ((MainActivity) activity).playback.mixVoices(), 22050);
            }
            if (pcm == null || pcm.length == 0) {
                say(activity, name + " has no drums for the kit to play: pick a WAV, or a MIDI with drums");
                return null;
            }
            String stem = name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
            java.io.File wav = new java.io.File(file.getParentFile(), stem.replace(' ', '_') + "-kit.wav");
            java.io.FileOutputStream out = new java.io.FileOutputStream(wav);
            try {
                out.write(AudioIo.encodeWav(pcm, 22050));
            } finally {
                out.close();
            }
            return wav;
        } catch (Exception ex) {
            say(activity, "Could not play " + name + " with the kit");
            return null;
        }
    }

    private static void say(Activity activity, String text) {
        if (activity instanceof MainActivity) ((MainActivity) activity).setNow(text);
        android.widget.Toast.makeText(activity, text, android.widget.Toast.LENGTH_LONG).show();
    }

    /** The library's reference (or result) files, each name and size once; empty when there are none or the library cannot be read. */
    static List<PromptVault.StoredFile> files(Activity activity, boolean results) {
        List<PromptVault.StoredFile> out = new ArrayList<PromptVault.StoredFile>();
        try {
            java.util.HashSet<String> seen = new java.util.HashSet<String>();
            PromptVault vault = PromptVault.open(activity.getFilesDir());
            for (PromptVault.StoredFile f : results ? vault.resultFiles() : vault.referenceFiles()) {
                if (seen.add(f.name + "\n" + f.size)) out.add(f);
            }
        } catch (Exception ex) {
            // No library (or the keystore is gone): nothing to browse.
        }
        return out;
    }

    /** What to do with the picked file, copied into PyJav's input folder (its name, and the copy). */
    interface Picked {
        void picked(String name, java.io.File file);
    }

    /**
     * Browse DB's video item, First frame as a reference image: the first frame (a PNG in PyJav's input
     * folder) fills the row as if picked; a picture's, Upscale and use as a reference image: ImageUpscaler
     * with it as its input (its result goes on as a reference from Picture ready).
     */
    static void refItem(final MainActivity app, PromptVault vault, final PromptVault.StoredFile file, String item, final Picked picked, final android.app.Dialog browser) {
        try {
            byte[] bytes = vault.fileBytes(file.versionId, file.which);
            if (MediaDir.UPSCALE_AS_REF.equals(item)) {
                RefImages.upscale(app, file.name, bytes, browser, null);
                return;
            }
            java.io.File video = RefImages.videoFile(app, file.name, bytes);
            RefImages.firstFrame(app, file.name, video.getAbsolutePath(), null, (name, png) -> {
                try {
                    java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
                    if (!dir.isDirectory()) dir.mkdirs();
                    java.io.File out = new java.io.File(dir, name);
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
                    try {
                        fos.write(png);
                    } finally {
                        fos.close();
                    }
                    if (browser != null && browser.isShowing()) browser.dismiss();
                    picked.picked(name, out);
                } catch (Exception ex) {
                    app.setNow("Could not keep the first frame of " + file.name);
                }
            });
        } catch (Exception ex) {
            app.setNow("Could not read " + file.name + ": " + ex.getMessage());
        }
    }

    static void browse(final Activity activity, final String[] values, final int index, final TextView label) {
        browse(activity, values, index, label, null);
    }

    /** For a Params file row: the pick fills it. `only`: SOUNDS or MIDIS lists only that kind (an audio or MIDI input). */
    static void browse(final Activity activity, final String[] values, final int index, final TextView label, String only) {
        browse(activity, only, (name, file) -> PyJavParams.assign(activity, values, index, label, file.getAbsolutePath(), " \u00b7 from DB"));
    }

    /** Reference files first, as before; result files when there are no reference files. */
    static void browse(final Activity activity, String only, Picked picked) {
        browse(activity, files(activity, false, only).isEmpty(), only, picked);
    }

    /** The `only` kind's files, then only those the A / I / V / S / T button picked last shows. */
    static List<PromptVault.StoredFile> shown(Activity activity, boolean results, String only) {
        List<PromptVault.StoredFile> out = new ArrayList<PromptVault.StoredFile>();
        // F: only the favourites; G: only the files of the group G shows.
        FileGroups.load(activity.getFilesDir());
        FileFavourites.load(activity.getFilesDir());
        // C and the tags read the files' prompts.
        MediaTags.load(activity.getFilesDir());
        FileFilter.use(FileFilter.BROWSE);
        DbFilter.current = FileFilter.normal(DbFilter.current);
        PromptVault vault;
        try {
            vault = PromptVault.open(activity.getFilesDir());
        } catch (Exception ex) {
            vault = null;
        }
        out.addAll(FileFilter.keep(files(activity, results, only), vault, DbFilter.current));
        return out;
    }

    /** Where each tab (Ref files, Result files) was scrolled to when the other was opened. */
    static final int[] scrollAt = new int[2];
    /** Set by a tab's button: the tab opening goes back to its place. */
    static boolean switched;
    /** The browser shown last, and a card's long press menu (for the tests). */
    static AlertDialog last;
    static AlertDialog menu;

    /** A I V S T, F (favourites) and G (a group). */
    static String[] withGroup() {
        // Without the types General settings leaves out (A when the one shown is).
        DbFilter.current = AppSettings.letter(DbFilter.current);
        return AppSettings.letters(DbFilter.WITH_FAV_GROUP);
    }

    /** A letter's (or a switch's, or a tag list's) pill: lit when on. */
    private static TextView letterPill(Activity activity, String text, boolean on, float density) {
        TextView b = new TextView(activity);
        b.setText(text);
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(16);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(8 * density);
        bg.setColor(Color.parseColor(on ? "#ECEBE6" : "#1B1D1F"));
        b.setBackground(bg);
        b.setTextColor(Color.parseColor(on ? "#0A0B0C" : "#ECEBE6"));
        return b;
    }

    private static LinearLayout.LayoutParams letterLp(float density, int gap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (40 * density), 1f);
        lp.setMargins(gap / 4, gap / 2, gap / 4, gap / 2);
        return lp;
    }

    /** The tab shown (Result files: true), and the one the last file used came from (Autosend's Randomize: its source). */
    static volatile boolean browsingResults, lastPickResults;

    static void browse(final Activity activity, final boolean results, final String only, final Picked picked) {
        browsingResults = results;
        FileFilter.use(FileFilter.BROWSE);
        final List<PromptVault.StoredFile> files = shown(activity, results, only);
        final PromptVault vault;
        try {
            vault = PromptVault.open(activity.getFilesDir());
        } catch (Exception ex) {
            return;
        }
        float density = activity.getResources().getDisplayMetrics().density;
        int gap = (int) (8 * density);
        int width = activity.getResources().getDisplayMetrics().widthPixels - (int) (80 * density);
        final int cell = Math.max((int) (100 * density), (width - gap) / 2);
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(gap * 2, 0, gap * 2, gap);
        // The tabs and the letters stay at the top; only the thumbnails scroll.
        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(gap * 2, gap, gap * 2, 0);
        final ScrollView[] scrolled = new ScrollView[1];
        final AlertDialog[] dialog = new AlertDialog[1];
        // Ref files / Result files: the list shown is lit; the other opens in its place.
        LinearLayout kinds = new LinearLayout(activity);
        kinds.setOrientation(LinearLayout.HORIZONTAL);
        for (int k = 0; k < 2; k++) {
            final boolean showResults = k == 1;
            android.widget.Button kind = new android.widget.Button(activity);
            kind.setText((showResults ? "Result files" : "Ref files") + " (" + shown(activity, showResults, only).size() + ")");
            kind.setTag(showResults ? "refs-kind:results" : "refs-kind:refs");
            kind.setEnabled(showResults != results);
            kind.setOnClickListener(v -> {
                // This tab's place is kept; the other opens where it was left.
                if (scrolled[0] != null) scrollAt[results ? 1 : 0] = scrolled[0].getScrollY();
                switched = true;
                if (dialog[0] != null) dialog[0].dismiss();
                browse(activity, showResults, only, picked);
            });
            kinds.addView(kind, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        top.addView(kinds);
        // A / I / V / S / T: all files, images, videos, sound files, text files; the one shown is lit.
        LinearLayout letters = new LinearLayout(activity);
        letters.setOrientation(LinearLayout.HORIZONTAL);
        FileGroups.load(activity.getFilesDir());
        FileFavourites.load(activity.getFilesDir());
        final Runnable again = () -> {
            if (dialog[0] != null) dialog[0].dismiss();
            browse(activity, results, only, picked);
        };
        for (final String letter : withGroup()) {
            if (FileFilter.isToggle(letter)) continue;
            boolean on = letter.equals(DbFilter.current);
            TextView b = letterPill(activity, letter, on, density);
            b.setTag("db-filter:" + letter);
            b.setContentDescription(DbFilter.label(letter));
            b.setOnClickListener(v -> {
                if (letter.equals(DbFilter.current)) return;
                DbFilter.current = letter;
                again.run();
            });
            letters.addView(b, letterLp(density, gap));
        }
        // F G C: switches with the letter (held: G the groups, C the categories).
        FilterRow.toggles(activity, letters, "db-filter:", DbFilter.current, (text, on) -> letterPill(activity, text, on, density),
            () -> letterLp(density, gap), again);
        top.addView(letters);
        // T1 T2 T3: the files with any of the tags picked.
        top.addView(FilterRow.tags(activity, "db-filter:", (text, on) -> letterPill(activity, text, on, density), () -> letterLp(density, gap), again));
        if (files.isEmpty()) {
            TextView none = new TextView(activity);
            none.setText("none");
            none.setPadding(0, gap, 0, gap);
            col.addView(none);
        }
        final ImageView[] thumbs = new ImageView[files.size()];
        final TextView[] marks = new TextView[files.size()];
        LinearLayout row = null;
        for (int i = 0; i < files.size(); i++) {
            final PromptVault.StoredFile file = files.get(i);
            if (i % 2 == 0) {
                row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
                rowLp.bottomMargin = gap;
                col.addView(row, rowLp);
            }
            FrameLayout frame = new FrameLayout(activity);
            frame.setBackgroundColor(Color.parseColor("#131416"));
            ImageView thumb = new ImageView(activity);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            String name = file.name == null ? "file" : file.name;
            int dot = name.lastIndexOf('.');
            TextView mark = new TextView(activity);
            mark.setText(dot >= 0 ? name.substring(dot + 1).toUpperCase() : "FILE");
            mark.setTextColor(Color.parseColor("#8A8B86"));
            mark.setGravity(Gravity.CENTER);
            frame.addView(thumb, new FrameLayout.LayoutParams(-1, cell));
            frame.addView(mark, new FrameLayout.LayoutParams(-1, cell));
            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setTag("refs-pick:" + name);
            card.addView(frame);
            TextView caption = new TextView(activity);
            caption.setText(FileFavourites.shown(file, name));
            caption.setMaxLines(2);
            caption.setPadding(0, gap / 2, 0, 0);
            card.addView(caption);
            TextView sub = new TextView(activity);
            sub.setText(file.shownTitle() + " · " + (file.size / 1024) + " KB");
            sub.setTextSize(11);
            sub.setMaxLines(1);
            card.addView(sub);
            // When it was kept: the newest come first.
            if (file.when().length() > 0) {
                TextView when = new TextView(activity);
                when.setText(file.when());
                when.setTag("refs-when");
                when.setTextSize(11);
                when.setTextColor(Color.parseColor("#D9A441"));
                card.addView(when);
            }
            card.setOnClickListener(v -> {
                lastPicked = file.versionId + ":" + file.which;
                if (use(activity, vault, file, picked) && dialog[0] != null) dialog[0].dismiss();
            });
            // Long press: Add to favourites (★ on the card), Add to group.
            final String shownName = name;
            card.setOnLongClickListener(v -> {
                final boolean fav = FileFavourites.is(file);
                // A video: First frame as a reference image (it fills the row); a picture: Upscale and use as a reference image.
                final String refRow = !(activity instanceof MainActivity) ? null : MediaDir.firstFrameRef(file.name) ? MediaDir.FIRST_FRAME_AS_REF
                    : MediaDir.kind(file.name) == MediaDir.PICTURE && AppSettings.showSogni() && !AppSettings.musicOnly() ? MediaDir.UPSCALE_AS_REF : null;
                java.util.List<CharSequence> rows = new java.util.ArrayList<CharSequence>(java.util.Arrays.asList(fav ? "Remove from favourites" : "Add to favourites",
                    FileGroups.ADD, MediaTags.TAGS, MediaTags.CATEGORY, Playlist.ADD, Playlist.ADD_DEFAULT, MediaDir.RENAME));
                if (refRow != null) rows.add(refRow);
                menu = new AlertDialog.Builder(activity)
                    .setTitle(shownName)
                    .setItems(rows.toArray(new CharSequence[0]), (d, w) -> {
                        if (w == 7) {
                            refItem((MainActivity) activity, vault, file, refRow, picked, dialog[0]);
                            return;
                        }
                        // Rename: the file's name in the DB (its prompt keeps it).
                        if (w == 6) {
                            rename(activity, vault, file, again);
                            return;
                        }
                        // Add to playlist (a list picked, or a new one), Add to default playlist.
                        if (w == 4 || w == 5) {
                            if (!(activity instanceof MainActivity)) return;
                            if (w == 4) PlaylistScreen.addTo((MainActivity) activity, Playlist.dbAddress(file), shownName);
                            else PlaylistScreen.addToDefault((MainActivity) activity, Playlist.dbAddress(file), shownName);
                        } else if (w == 2 || w == 3) {
                            if (!(activity instanceof MainActivity)) return;
                            if (w == 2) TagDialogs.tags((MainActivity) activity, shownName, file.size, null);
                            else TagDialogs.category((MainActivity) activity, shownName, file.size, null);
                        } else if (w == 0) {
                            boolean now = FileFavourites.toggle(file);
                            if (activity instanceof MainActivity) ((MainActivity) activity).setNow(shownName + (now ? " added to favourites" : " taken out of favourites"));
                            again.run();
                        } else {
                            GroupDialogs.addTo(activity, FileGroups.keys(file), shownName, FileFilter.active() ? again : null);
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
                return true;
            });
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(cell, -2);
            if (i % 2 == 1) cardLp.leftMargin = gap;
            row.addView(card, cardLp);
            if ((file.versionId + ":" + file.which).equals(lastPicked)) {
                // The file picked last: outlined, and scrolled to.
                android.graphics.drawable.GradientDrawable lit = new android.graphics.drawable.GradientDrawable();
                lit.setStroke((int) (2 * density), Color.parseColor("#ECEBE6"));
                lit.setCornerRadius(6 * density);
                card.setBackground(lit);
                card.setContentDescription("refs-last");
                lastRow = row;
            }
            thumbs[i] = thumb;
            marks[i] = mark;
        }
        final ScrollView scroll = new ScrollView(activity);
        scroll.setTag("refs-scroll");
        scroll.addView(col);
        scrolled[0] = scroll;
        final android.view.View toRow = lastRow;
        lastRow = null;
        // Back on a tab: where it was left; opened anew: the file picked last.
        final int back = switched ? scrollAt[results ? 1 : 0] : -1;
        switched = false;
        if (back >= 0) scroll.post(() -> scroll.scrollTo(0, back));
        else if (toRow != null) scroll.post(() -> scroll.scrollTo(0, Math.max(0, toRow.getTop() - gap)));
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.addView(top);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
        dialog[0] = new AlertDialog.Builder(activity)
            .setTitle((results ? "Result files" : "Reference files") + FileFilter.title())
            .setView(page)
            .setNegativeButton("Cancel", null)
            .show();
        last = dialog[0];
        // Previews come in the background, as on the Prompts page (no "Processing DB" for them).
        new Thread(() -> {
            PromptVault.quiet(true);
            for (int i = 0; i < files.size(); i++) {
                if (dialog[0] == null || !dialog[0].isShowing()) return;
                PromptVault.StoredFile f = files.get(i);
                if (PromptSheet.thumbSkips(f.name)) continue;
                final Bitmap bitmap = PromptSheet.refThumb(activity, f.name, vault.fileBytes(f.versionId, f.which), cell);
                if (bitmap == null) continue;
                final int at = i;
                activity.runOnUiThread(() -> {
                    thumbs[at].setImageBitmap(bitmap);
                    marks[at].setVisibility(android.view.View.GONE);
                });
            }
        }, "pulsekit-ref-thumbs").start();
    }

    /** The file picked last ("version:which"): Browse DB opens scrolled to it, outlined. */
    static String lastPicked;
    private static android.view.View lastRow;

    /** Copies the stored file into PyJav's input folder and hands it on; false when it cannot. */
    static boolean use(Activity activity, PromptVault vault, PromptVault.StoredFile file, Picked picked) {
        try {
            byte[] bytes = vault.fileBytes(file.versionId, file.which);
            if (bytes == null || bytes.length == 0) return false;
            java.io.File dir = new java.io.File(activity.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.File out = new java.io.File(dir, (file.name == null ? "reference" : file.name).replace('/', '_').replace(' ', '_'));
            java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
            try {
                fos.write(bytes);
            } finally {
                fos.close();
            }
            // Written again from the library when the phone empties the temp folder (InputOrigins).
            InputOrigins.record(activity.getFilesDir(), out.getAbsolutePath(), file.versionId, file.which);
            lastPickResults = browsingResults;
            picked.picked(file.name, out);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }
}
