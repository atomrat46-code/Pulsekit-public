package pulsekit;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * After a run that made pictures (SogniChat's tool results), a dialog shows them, each under its
 * file name, scaled to the screen. The files are already kept (Downloads or the program files
 * folder); this only shows them.
 */
final class PictureOffer {
    /** Picture ready's Full screen preview: the picture on the whole screen, pinch to zoom, drag to look around, Close. */
    static final String FULL_SCREEN = "Full screen preview";
    /** The full screen preview shown last (the tests). */
    static android.app.Dialog fullShown;

    static void fullScreen(final MainActivity app, String name, byte[] bytes) {
        android.util.DisplayMetrics dm = app.getResources().getDisplayMetrics();
        int side = Math.max(dm.widthPixels, dm.heightPixels);
        // (Read no bigger than the screen: a large render held full size ran short of memory.)
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= side) sample *= 2;
        o = new android.graphics.BitmapFactory.Options();
        o.inSampleSize = sample;
        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
        if (bm == null) {
            app.setNow("Full screen preview: the picture could not be read");
            return;
        }
        final android.app.Dialog d = new android.app.Dialog(app, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(app);
        frame.setBackgroundColor(0xff000000);
        final android.widget.ImageView image = new android.widget.ImageView(app);
        image.setTag("picture-full");
        image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        image.setImageBitmap(bm);
        frame.addView(image, new android.widget.FrameLayout.LayoutParams(-1, -1));
        TextView title = app.text(name, 13, false);
        title.setPadding(app.dp(12), app.dp(10), app.dp(12), app.dp(6));
        title.setBackgroundColor(0x88000000);
        frame.addView(title, new android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.TOP));
        TextView close = app.pill("Close", true, v -> d.dismiss());
        close.setTag("picture-full-close");
        android.widget.FrameLayout.LayoutParams cl = new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.BOTTOM | android.view.Gravity.END);
        cl.setMargins(0, 0, app.dp(12), app.dp(12));
        frame.addView(close, cl);
        // Pinch to zoom (1x to 6x); one finger moves a zoomed picture; a double tap back to the whole picture.
        final android.view.ScaleGestureDetector pinch = new android.view.ScaleGestureDetector(app, new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(android.view.ScaleGestureDetector g) {
                float s = Math.max(1f, Math.min(6f, image.getScaleX() * g.getScaleFactor()));
                image.setScaleX(s);
                image.setScaleY(s);
                if (s == 1f) {
                    image.setTranslationX(0);
                    image.setTranslationY(0);
                }
                return true;
            }
        });
        final android.view.GestureDetector taps = new android.view.GestureDetector(app, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(android.view.MotionEvent e) {
                image.setScaleX(1f);
                image.setScaleY(1f);
                image.setTranslationX(0);
                image.setTranslationY(0);
                return true;
            }

            @Override
            public boolean onScroll(android.view.MotionEvent e1, android.view.MotionEvent e2, float dx, float dy) {
                if (image.getScaleX() <= 1f || pinch.isInProgress()) return false;
                image.setTranslationX(image.getTranslationX() - dx);
                image.setTranslationY(image.getTranslationY() - dy);
                return true;
            }
        });
        frame.setOnTouchListener((v, ev) -> {
            pinch.onTouchEvent(ev);
            taps.onTouchEvent(ev);
            return true;
        });
        d.setContentView(frame);
        d.setOnDismissListener(x -> image.setImageDrawable(null));
        fullShown = d;
        d.show();
    }

    private PictureOffer() {}

    static boolean isPicture(String name) {
        return name != null && name.toLowerCase().matches(".+\\.(png|jpe?g|webp|gif)");
    }

    /** Shows the run's pictures; false when it made none that decode. */
    /** The next dialog's title instead of "Picture ready" (the batch log's "Image preview"), once. */
    static String titleNext;
    /** The next dialog's picture shown with its path ("folder/name"), once (the batch log's Image preview). */
    static String pathNext;

    static String takeTitle(String usual) {
        String t = titleNext;
        titleNext = null;
        return t != null ? t : usual;
    }

    static boolean offer(MainActivity app, JavaRun.Result result) {
        if (result == null || result.files == null) return false;
        List<JavaRun.FileOut> pictures = new ArrayList<JavaRun.FileOut>();
        for (JavaRun.FileOut f : result.files) if (isPicture(f.name) && f.bytes != null && f.bytes.length > 0) pictures.add(f);
        if (pictures.isEmpty()) return false;
        // Opened from another screen (Downloads' Preview): a picture taken on as a reference closes it, and Return opens it again.
        final RefImages.From from = RefImages.take();
        int width = app.getResources().getDisplayMetrics().widthPixels;
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(8), app.dp(12), app.dp(8));
        // Opened from a batch log: Previous and Next go through its pictures and videos.
        final AlertDialog[] self = {null};
        navRow(app, col, self);
        int shown = 0;
        for (JavaRun.FileOut f : pictures) {
            // General settings > Show images off: the picture is not shown (its name and items still are).
            Bitmap b = AppSettings.shows("I") ? decode(f.bytes, width) : null;
            String label = pathNext != null && pictures.size() == 1 ? pathNext : f.name;
            TextView name = app.text(label + (b == null ? (AppSettings.shows("I") ? " (no preview)" : " (not shown: Show images is off)") : ""), 13, false);
            name.setPadding(0, app.dp(shown == 0 ? 0 : 12), 0, app.dp(4));
            col.addView(name);
            // Reference, Result, Save to file: under the name, above the picture (in view without scrolling).
            android.view.View saves = ReadySave.row(app, f.name, f.bytes, null);
            // Edit: a prompt for SogniPedit, run on this picture off the screen (the prompt used last offered again).
            if (saves instanceof android.view.ViewGroup && ((android.view.ViewGroup) saves).getChildAt(0) instanceof LinearLayout) {
                final JavaRun.FileOut toEdit = f;
                TextView editB = app.outline(AutoRender.EDIT, false, v -> askEdit(app, toEdit.name, toEdit.bytes));
                editB.setTag("picture-edit:" + f.name);
                ((LinearLayout) ((android.view.ViewGroup) saves).getChildAt(0)).addView(editB);
                // ☆ / ★: the picture a favourite file (or not).
                final TextView star = app.outline(isFavourite(app, f.name, f.bytes.length) ? "\u2605" : "\u2606", false, null);
                star.setTag("picture-favourite:" + f.name);
                star.setOnClickListener(v -> {
                    toggleFavourite(app, toEdit.name, toEdit.bytes.length);
                    star.setText(isFavourite(app, toEdit.name, toEdit.bytes.length) ? "\u2605" : "\u2606");
                });
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
                slp.leftMargin = app.dp(6);
                ((LinearLayout) ((android.view.ViewGroup) saves).getChildAt(0)).addView(star, slp);
            }
            col.addView(saves);
            boolean hidden = !AppSettings.shows("I");
            if (b == null && !hidden) continue;
            final android.view.View view;
            // The picture into another program, as its Reference file 1 or 2.
            final JavaRun.FileOut pic = f;
            // Crop image (its long press): a frame over the picture; the crop's long press saves it,
            // takes it on as a reference, or upscales it.
            final CropLayer[] crop = new CropLayer[1];
            if (b != null) {
                ImageView image = new ImageView(app);
                image.setImageBitmap(b);
                image.setAdjustViewBounds(true);
                // At most 45% of the screen high: Process as a reference shows under it without scrolling.
                image.setMaxHeight(app.getResources().getDisplayMetrics().heightPixels * 45 / 100);
                view = image;
                android.widget.FrameLayout holder = new android.widget.FrameLayout(app);
                holder.addView(image, new android.widget.FrameLayout.LayoutParams(-1, -2));
                crop[0] = CropLayer.over(app, holder, image, pic.name, new Cropped(app, pic.bytes, from));
                view.setTag("picture-offer:" + f.name);
                col.addView(holder, new LinearLayout.LayoutParams(-1, -2));
            } else {
                // Not shown: held, it still has the picture's items.
                view = app.pill("Hold for its items", false, null);
                view.setTag("picture-offer:" + f.name);
                col.addView(view, new LinearLayout.LayoutParams(-1, -2));
            }
            // Long press: Add to favourites, Add to group.
            view.setOnLongClickListener(v -> {
                java.util.List<String> base = new ArrayList<String>(java.util.Arrays.asList(isFavourite(app, pic.name, pic.bytes.length) ? FileFavourites.REMOVE_SHORT : FileFavourites.ADD_SHORT, FileGroups.ADD,
                    MediaTags.ADD_TAG, MediaTags.ADD_CATEGORY, Playlist.ADD));
                if (crop[0] != null) base.add(CropBox.CROP);
                base.add(UPSCALE);
                base.add(CollectionsScreen.ADD_AVATARS_ITEM);
                if (crop[0] != null) base.add(CollectionsScreen.CROP_ADD_AVATARS);
                base.add(EDIT_IMAGE);
                base.add(AutoRender.CLEAN_UP);
                base.add(AutoRender.REMOVE_PEOPLE);
                base.add(FULL_SCREEN);
                final String[] picItems = TagDialogs.withUseLast(app, base.toArray(new String[0]), ReadyRecent.IMAGE);
                menu = new AlertDialog.Builder(app)
                    .setTitle(pic.name)
                    .setItems(picItems, (d, w) -> {
                        String it = picItems[w];
                        if (it.equals(FULL_SCREEN)) fullScreen(app, pic.name, pic.bytes);
                        else if (it.equals(CropBox.CROP) && crop[0] != null) crop[0].start();
                        else if (it.equals(UPSCALE)) upscale(app, pic.name, pic.bytes);
                        else if (it.equals(CollectionsScreen.CROP_ADD_AVATARS) && crop[0] != null) crop[0].startForAvatars();
                        else if (it.equals(CollectionsScreen.ADD_AVATARS_ITEM)) CollectionsScreen.addToAvatars(app, MediaCollections.KIND_FILE, addressOf(pic.name), pic.name, pic.bytes.length);
                        else if (it.equals(EDIT_IMAGE)) askEdit(app, pic.name, pic.bytes);
                        else if (it.equals(AutoRender.CLEAN_UP)) cleanUp(app, pic.name, pic.bytes, false);
                        else if (it.equals(AutoRender.REMOVE_PEOPLE)) cleanUp(app, pic.name, pic.bytes, true);
                        else if (it.equals(Playlist.ADD)) PlaylistScreen.addReady(app, pic.name, pic.bytes, null);
                        else if (w == 0) toggleFavourite(app, pic.name, pic.bytes.length);
                        else if (it.equals(FileGroups.ADD)) GroupDialogs.addTo(app, groupKeys(app, pic.name, pic.bytes.length), pic.name, null, ReadyRecent.IMAGE);
                        else if (it.equals(MediaTags.ADD_TAG)) TagDialogs.tags(app, pic.name, pic.bytes.length, null, ReadyRecent.IMAGE);
                        else if (it.startsWith(ReadyRecent.USE_LAST)) TagDialogs.useLast(app, pic.name, pic.bytes.length, ReadyRecent.IMAGE);
                        else if (it.equals(ReadyRecent.USE_ALL)) TagDialogs.useAll(app, pic.name, pic.bytes.length, ReadyRecent.IMAGE, pic.bytes, null);
                        else TagDialogs.category(app, pic.name, pic.bytes.length, null, ReadyRecent.IMAGE);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
                return true;
            });
            // Process as a reference: Picture ready closes only on its Open (Cancel there keeps it).
            TextView process = app.outline("Process as a reference", false, v -> {
                if (from != null) {
                    if (last != null) last.dismiss();
                    RefImages.process(app, pic.name, pic.bytes, from);
                } else ProcessRefDialog.open(app, pic.name, pic.bytes, last, null, null);
            });
            process.setTag("picture-ref:" + f.name);
            // Autosend: the picture (and a prompt) to a recent program, run off the screen; what it made shown.
            TextView autosend = app.outline(AutoRender.AUTOSEND, false, v -> askAutosend(app, pic.name, pic.bytes));
            autosend.setTag("picture-autosend:" + f.name);
            LinearLayout procRow = app.row();
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
            plp.rightMargin = app.dp(6);
            procRow.addView(process, plp);
            procRow.addView(autosend, new LinearLayout.LayoutParams(-2, -2));
            col.addView(procRow);
            // Add to PL (a playlist picked, or a new one) and Add to thumbs PL (a thumbnail of it, its original kept with it).
            TextView toPl = app.outline(PlaylistScreen.ADD_PL, false, v -> PlaylistScreen.addPicture(app, pic.name, pic.bytes));
            toPl.setTag("picture-playlist:" + f.name);
            TextView toThumbs = app.outline(PlaylistScreen.ADD_THUMBS_PL, false, v -> PlaylistScreen.addThumb(app, pic.name, pic.bytes, addressOf(pic.name)));
            toThumbs.setTag("picture-thumbs-playlist:" + f.name);
            LinearLayout plRow = app.row();
            plRow.setPadding(0, app.dp(4), 0, 0);
            plRow.addView(toPl, plp);
            plRow.addView(toThumbs, new LinearLayout.LayoutParams(-2, -2));
            col.addView(plRow);
            shownBytes = pic.bytes;
            shown++;
        }
        if (shown == 0) return false;
        ScrollView scroll = new ScrollView(app);
        scroll.addView(col);
        AlertDialog.Builder b = new AlertDialog.Builder(app)
            .setTitle(takeTitle(pictures.size() == 1 ? "Picture ready" : pictures.size() + " pictures ready"))
            .setView(scroll)
            .setPositiveButton("Close", null);
        // Files made one after another (a batch, SogniChat's folder with Auto render): Stop run ends them.
        if (app.pyJav != null && app.pyJav.pkMultiRunning()) b.setNegativeButton(BatchQueue.STOP_RUN, (d, w) -> askStop(app));
        // Made by a chain (Document ready's Auto render, SogniPadd's Chain): Back to the screen that chained it.
        // The batch log's Image preview: Delete on the left (asked first).
        final Runnable delete = deleteNext;
        deleteNext = null;
        if (delete != null) b.setNeutralButton(DELETE, null);
        else ReadyBack.addTo(b);
        last = b.show();
        self[0] = last;
        if (delete != null) last.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> delete.run());
        return true;
    }

    /** Stop run's question (asked first: a tap by mistake ends a whole batch). */
    static AlertDialog stopAsk;

    static void askStop(MainActivity app) {
        stopAsk = new AlertDialog.Builder(app).setTitle("Stop the run?").setMessage("The batch stops, and the run in progress too.")
            .setPositiveButton("Stop", (d, w) -> app.pyJav.pkStopMulti()).setNegativeButton("Keep running", null).show();
    }

    /** The picture shown last (Img and Txt to Avatar editor: kept when its own place cannot be read). */
    static volatile byte[] shownBytes;
    static final String OPEN_TEXT = "Open text", IMG_TXT = "Img and Txt to Avatar editor";
    /** The Text button's menu shown last (the tests). */
    static AlertDialog textMenu;

    /** The batch log's Delete for the next preview (consumed by it), or null. */
    static Runnable deleteNext;
    static final String DELETE = "Delete";

    /** Where the picture is (the batch log's preview: its address; else where this run saved it; else its name). */
    static String addressOf(String name) {
        if (name.equals(LogsScreen.previewed) && LogsScreen.previewedAt != null) return LogsScreen.previewedAt;
        for (java.util.Map.Entry<String, String> e : ArtJava.SAVED.entrySet()) if (e.getKey().endsWith("/" + name)) return e.getValue() != null ? e.getValue() : e.getKey();
        return name;
    }

    /** Edit's prompt window, the replace question, the load question and Autosend's window shown last (the tests). */
    static AlertDialog editAsk, replaceAsk, loadAsk, autosendAsk;
    static final String EDIT_PROMPT_KEY = "pk-edit-prompt", EDIT_FILE_KEY = "pk-edit-file", AUTOSEND_KEY = "pk-autosend-program", AUTOSEND_PROMPT_KEY = "pk-autosend-prompt";
    static final String EDIT_IMAGE = "Edit image";
    static final String[] LOAD_CHOICES = {"Replace the text", "Add to the beginning", "Add to the end"};

    /** A saved edit text read into `prompt`: replacing it, before it or after it (asked; Cancel leaves it). */
    static void loaded(MainActivity app, android.widget.EditText prompt, String text, String from) {
        final String add = text == null ? "" : text.trim();
        loadAsk = new AlertDialog.Builder(app).setTitle("Use " + from + "?")
            .setItems(LOAD_CHOICES, (d, w) -> {
                String now = prompt.getText().toString().trim();
                prompt.setText(w == 0 || now.isEmpty() ? add : w == 1 ? add + "\n" + now : now + "\n" + add);
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** Edit: the prompt (the one used last in it), OK runs SogniPedit on the picture silently. */
    static void askEdit(MainActivity app, String name, byte[] png) {
        // Where it is (unknown: the edited picture is only saved, no replacing offered).
        final String at = addressOf(name), where = at.equals(name) ? null : at;
        final android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        final android.widget.EditText prompt = new android.widget.EditText(app);
        prompt.setTag("picture-edit-prompt");
        prompt.setMinLines(4);
        prompt.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        prompt.setHint("What SogniPedit changes in the picture");
        prompt.setText(prefs.getString(EDIT_PROMPT_KEY, ""));
        LinearLayout box = app.col();
        box.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        // Diskette: a saved edit text (the Media browser on its Text files); asked how it goes in.
        TextView load = app.outline("\uD83D\uDCBE", false, v -> {
            MediaBrowser b = MediaBrowser.choose(app, (fname, file) -> {
                try {
                    String text = new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
                    if (MediaBrowser.chosenFrom != null) prefs.edit().putString(EDIT_FILE_KEY, MediaBrowser.chosenFrom).apply();
                    loaded(app, prompt, text, fname);
                } catch (Exception ex) {
                    app.setNow("Could not read " + fname);
                }
            }, null);
            if (b != null) {
                b.searchType = "T";
                b.refilter();
            }
        });
        load.setTag("picture-edit-load");
        LinearLayout loadRow = app.row();
        loadRow.addView(load, new LinearLayout.LayoutParams(-2, -2));
        box.addView(loadRow);
        box.addView(prompt, new LinearLayout.LayoutParams(-1, -2));
        // Save (back into the text read last; none: as Save as) and Save as (a place picked).
        LinearLayout saves = app.row();
        TextView save = app.outline("Save", false, v -> {
            String file = prefs.getString(EDIT_FILE_KEY, null);
            String text = prompt.getText().toString();
            if (file == null) SaveText.save(app, "edit-prompt.txt", text);
            else LogsScreen.writeBack(app, file.replaceAll("^.*/", ""), file, text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        });
        save.setTag("picture-edit-save");
        TextView saveAs = app.outline("Save as", false, v -> SaveText.save(app, "edit-prompt.txt", prompt.getText().toString()));
        saveAs.setTag("picture-edit-save-as");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.rightMargin = app.dp(6);
        saves.addView(save, slp);
        saves.addView(saveAs, new LinearLayout.LayoutParams(-2, -2));
        saves.setPadding(0, app.dp(6), 0, 0);
        box.addView(saves);
        editAsk = new AlertDialog.Builder(app).setTitle(AutoRender.EDIT + " \u00b7 " + name).setView(box)
            .setPositiveButton("OK", (d, w) -> {
                String p = prompt.getText().toString().trim();
                if (p.isEmpty()) {
                    app.setNow("Edit: no prompt given");
                    return;
                }
                prefs.edit().putString(EDIT_PROMPT_KEY, p).apply();
                edit(app, name, png, p, where);
            })
            .setNegativeButton("Cancel", null).show();
    }

    static void edit(MainActivity app, String name, byte[] png, String prompt, String where) {
        try {
            java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.File in = new java.io.File(dir, name.replaceAll("[\\\\/:*?\"<>|]", "_"));
            java.nio.file.Files.write(in.toPath(), png);
            if (app.pyJav != null) app.pyJav.pkEdit(name, in.getAbsolutePath(), prompt, where);
        } catch (Exception ex) {
            app.setNow("Could not hand " + name + " to SogniPedit: " + ex.getMessage());
        }
    }

    /** After Edit: the old picture (at `where`) replaced by the edited one, if wanted. */
    static void askReplace(MainActivity app, String name, String where, JavaRun.Result made) {
        if (made == null || made.files == null || where == null) return;
        byte[] got = null;
        for (JavaRun.FileOut f : made.files) if (isPicture(f.name) && f.bytes != null && f.bytes.length > 0) {
            got = f.bytes;
            break;
        }
        if (got == null) return;
        final byte[] bytes = got;
        replaceAsk = new AlertDialog.Builder(app).setTitle("Replace the picture?")
            .setMessage("Replace " + name + " with the edited picture? (The edited one is saved on its own too.)")
            .setPositiveButton("Replace", (d, w) -> LogsScreen.writeBack(app, name, where, bytes))
            .setNegativeButton("Keep both", null).create();
        // At the top: the edited picture under it stays in view.
        if (replaceAsk.getWindow() != null) replaceAsk.getWindow().setGravity(android.view.Gravity.TOP);
        replaceAsk.show();
    }

    /** Autosend: a program from PyJav's Select program list (the one picked last first) and a prompt; OK runs it on the picture off the screen. */
    static void askAutosend(MainActivity app, String name, byte[] png) {
        autosendDialog(app, AutoRender.AUTOSEND + " \u00b7 " + name, AUTOSEND_KEY, AUTOSEND_PROMPT_KEY, (program, p) -> {
            try {
                java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
                if (!dir.isDirectory()) dir.mkdirs();
                java.io.File in = new java.io.File(dir, name.replaceAll("[\\\\/:*?\"<>|]", "_"));
                java.nio.file.Files.write(in.toPath(), png);
                if (app.pyJav != null) app.pyJav.pkAutosend(program, name, in.getAbsolutePath(), p);
            } catch (Exception ex) {
                app.setNow("Could not hand " + name + " to " + program + ": " + ex.getMessage());
            }
        });
    }

    /** The extra Reference file set in an Autosend window ({path, "swap" or ""}), or null when it is not used. */
    /** A video's first frame (as a picture file), else the path as it is. */
    static String asPicture(String path) {
        if (path == null || path.isEmpty() || !FirstFrames.video(path)) return path;
        java.io.File frame = FirstFrames.frameOf(new java.io.File(path));
        return frame != null ? frame.getAbsolutePath() : path;
    }

    /** Variate's button, and its window shown last (the tests). */
    static final String VARIATE = "Variate";
    static AlertDialog variateAsk;

    /** Variate: the alternative prompt in a text area; OK keeps it. */
    static void alternativePrompt(final MainActivity app, final String programKey) {
        final android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        final android.widget.EditText area = new android.widget.EditText(app);
        area.setTag("autosend-variate-prompt");
        area.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        area.setSingleLine(false);
        area.setMinLines(6);
        area.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        area.setHint("Alternative prompt: each picture sent with this one or the prompt above, at random (without the extra Reference file)");
        area.setText(prefs.getString(programKey + "-alt-prompt", ""));
        LinearLayout box = app.col();
        box.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        box.addView(area, new LinearLayout.LayoutParams(-1, -2));
        // Randomize: one of the two prompts at random for each picture; Multiple: the prompt, then the alternative one.
        final android.widget.Spinner mode = new android.widget.Spinner(app);
        mode.setTag("autosend-variate-mode");
        android.widget.ArrayAdapter<String> modes = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, VARIATE_MODES);
        modes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mode.setAdapter(modes);
        mode.setSelection(MULTIPLE.equals(prefs.getString(programKey + "-alt-mode", "")) ? 1 : 0);
        box.addView(mode, new LinearLayout.LayoutParams(-1, -2));
        // Secondary autosend with Multiple: Autosend 1's two pictures, each with its own prompt (Autosend 1 with Variate's Multiple too).
        final android.widget.CheckBox pairs = new android.widget.CheckBox(app);
        // (A chain step's: the files the step before made with its two prompts, videos or pictures.)
        final boolean chainStep = programKey.startsWith("pk-chainstep-");
        pairs.setText(chainStep ? pairsChain(app, prefs.getString(programKey, "")) : PAIRS);
        pairs.setTag("autosend-variate-pairs");
        pairs.setChecked(prefs.getBoolean(programKey + "-alt-pairs", false));
        final boolean second = programKey.contains("autosend2") || chainStep;
        pairs.setVisibility(second && mode.getSelectedItemPosition() == 1 ? android.view.View.VISIBLE : android.view.View.GONE);
        mode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                pairs.setVisibility(second && position == 1 ? android.view.View.VISIBLE : android.view.View.GONE);
            }

            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        box.addView(pairs);
        variateAsk = new AlertDialog.Builder(app).setTitle("Alternative prompt").setView(box)
            .setPositiveButton("OK", (d, w) -> {
                prefs.edit().putString(programKey + "-alt-prompt", area.getText().toString().trim()).putString(programKey + "-alt-mode", mode.getSelectedItemPosition() == 1 ? MULTIPLE : RANDOMIZE)
                    .putBoolean(programKey + "-alt-pairs", pairs.isChecked()).apply();
                app.setNow("Variate: the alternative prompt kept");
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** Variate's modes: one of the two prompts at random, or both one after the other. */
    static final String RANDOMIZE = "Randomize", MULTIPLE = "Multiple";
    static final String[] VARIATE_MODES = {RANDOMIZE + ": the prompt or the alternative one, at random", MULTIPLE + ": the prompt, then the alternative one"};

    /** Secondary autosend's Multiple: Autosend 1's two output images, each with its own prompt. */
    static final String PAIRS = "Process both output images from Autosend 1";
    /** A chain step's Multiple: the step before's two output files (its prompt's and its alternative prompt's), each with its own prompt. */
    static final String PAIRS_CHAIN = "Process both output videos (the step before's: its prompt's with the prompt, its alternative prompt's with the alternative prompt)";

    /**
     * A chain step's checkbox as its program takes them: videos (SogniJoin), images (a picture program) or files (SogniChat:
     * pictures, videos, sound and text alike).
     */
    static String pairsChain(MainActivity app, String program) {
        String what = "images";
        if (program != null && !program.isEmpty()) {
            if ("SogniChat.java".equals(program)) what = "files";
            else {
                String text = PyJavParams.programTextOf(app, program);
                if (text != null && Chains.takesVideo(PyJavHints.status(program, text, null))) what = "videos";
            }
        }
        return PAIRS_CHAIN.replace("output videos", "output " + what);
    }

    /** Process both output videos (or images) ticked, with Variate's Multiple and an alternative prompt. */
    static boolean pairsTicked(MainActivity app, String key) {
        return app.getSharedPreferences(MainActivity.UI_PREFS, 0).getBoolean(key + "-alt-pairs", false) && altPromptOf(app, key) != null && altMultiple(app, key);
    }

    /**
     * Process both output images from Autosend 1, ticked and in force: the Secondary autosend's Variate on with Multiple and
     * an alternative prompt, and Autosend 1's (`firstKey`) too; else false (the dropdown's choice as it is).
     */
    static boolean pairsActive(MainActivity app, String secondKey, String firstKey) {
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        return prefs.getBoolean(secondKey + "-alt-pairs", false) && altPromptOf(app, secondKey) != null && altMultiple(app, secondKey) && altPromptOf(app, firstKey) != null && altMultiple(app, firstKey);
    }

    /** Variate's Multiple: each picture sent with both prompts, one after the other. */
    static boolean altMultiple(MainActivity app, String programKey) {
        return MULTIPLE.equals(app.getSharedPreferences(MainActivity.UI_PREFS, 0).getString(programKey + "-alt-mode", ""));
    }

    /** Variate's alternative prompt when it is ticked and written, else null. */
    static String altPromptOf(MainActivity app, String programKey) {
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        String alt = prefs.getString(programKey + "-alt-prompt", "").trim();
        return prefs.getBoolean(programKey + "-alt-on", false) && !alt.isEmpty() ? alt : null;
    }

    /** Randomize's sources. */
    static final String SRC_REFS = "db-ref", SRC_RESULTS = "db-result";
    static final java.util.regex.Pattern PICTURE = java.util.regex.Pattern.compile("(?i).+\\.(png|jpe?g|webp)$");

    /** A file Choose file gave: its folder as Randomize's source ("tree|<tree>|<document>", "dir|<path>"), or "" when not known. */
    static String sourceOfPicked(java.io.File f) {
        String[] o = f == null ? null : MediaBrowser.ORIGIN.get(f.getAbsolutePath());
        if (o == null || o.length < 2 || o[1] == null || o[1].isEmpty()) return "";
        return o[0] != null && !o[0].isEmpty() ? "tree|" + o[0] + "|" + o[1] : "dir|" + o[1];
    }

    static String sourceLabel(String src) {
        if (src == null || src.isEmpty()) return "(not known: pick the file with Choose file or Browse DB; else the file itself is used)";
        if (SRC_REFS.equals(src)) return "the DB's Reference files";
        if (SRC_RESULTS.equals(src)) return "the DB's Result files";
        String[] p = src.split("\\|", 3);
        return "the folder " + MediaDir.label(p.length == 3 ? FolderPaths.fromDocId(p[2]) != null ? FolderPaths.fromDocId(p[2]) : p[2] : p.length > 1 ? p[1] : src);
    }

    /** What Randomize said last (the tests), and the run's log line. */
    static volatile String randomNote;

    static void note(MainActivity app, String line) {
        randomNote = line;
        try {
            if (app.pyJav != null) app.pyJav.pkAddLogLine(line);
        } catch (Exception ignored) {
            // the batch goes on
        }
    }

    /** A file kept from the DB (its name, spaces as "_"): the Reference files or the Result files that have one of its name; else "". */
    static String sourceByName(MainActivity app, String path) {
        if (path == null || path.isEmpty()) return "";
        String name = new java.io.File(path).getName();
        for (boolean results : new boolean[] {false, true}) {
            for (PromptVault.StoredFile f : RefBrowser.files(app, results)) {
                if (f.name == null) continue;
                String n = f.name.replace('/', '_').replace(' ', '_');
                if (n.equals(name) || f.name.equals(name) || n.replaceAll("[\\\\/:*?\"<>|]", "_").equals(name)) return results ? SRC_RESULTS : SRC_REFS;
            }
        }
        return "";
    }

    /** What Randomize picked last (the tests). */
    static volatile String randomRefSaid;

    /**
     * Randomize (Use extra Reference file and it ticked, the source known): each call a random picture from the source, as a
     * file of its own; null when Randomize is off, else the pictures there are read once.
     */
    static java.util.function.Supplier<String> refEach(final MainActivity app, String programKey) {
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        if (!prefs.getBoolean(programKey + "-ref-on", false) || !prefs.getBoolean(programKey + "-ref-random", false)) return null;
        String known = prefs.getString(programKey + "-ref-src", "");
        // (Picked before its source was kept, or with Recent: the DB's Reference or Result files when one there has its name.)
        String byName = sourceByName(app, prefs.getString(programKey + "-ref", ""));
        // (A DB source that does not have the file, while the other DB list does: that one.)
        if (known.isEmpty() || (SRC_REFS.equals(known) || SRC_RESULTS.equals(known)) && !byName.isEmpty() && !byName.equals(known)) known = byName;
        final String src = known;
        if (src.isEmpty()) {
            note(app, "Randomize: where the reference file came from is not known (pick it again with Choose file or Browse DB); the file itself is used");
            return null;
        }
        final java.io.File dir = new java.io.File(app.getFilesDir(), "autosend-ref-random");
        dir.mkdirs();
        final java.util.Random random = new java.util.Random();
        if (SRC_REFS.equals(src) || SRC_RESULTS.equals(src)) {
            final java.util.List<PromptVault.StoredFile> pool = new java.util.ArrayList<PromptVault.StoredFile>();
            for (PromptVault.StoredFile f : RefBrowser.files(app, SRC_RESULTS.equals(src))) if (f.name != null && PICTURE.matcher(f.name).matches()) pool.add(f);
            note(app, pool.isEmpty() ? "Randomize: no pictures in " + sourceLabel(src) + "; the file itself is used" : "Randomize: each reference a random one of " + pool.size() + " pictures in " + sourceLabel(src));
            if (pool.isEmpty()) return null;
            return () -> {
                try {
                    PromptVault.StoredFile f = pool.get(random.nextInt(pool.size()));
                    byte[] b = PromptVault.open(app.getFilesDir()).fileBytes(f.versionId, f.which);
                    if (b == null || b.length == 0) return null;
                    java.io.File to = new java.io.File(dir, f.name.replaceAll("[\\\\/:*?\"<>|]", "_"));
                    java.nio.file.Files.write(to.toPath(), b);
                    randomRefSaid = f.name;
                    return to.getAbsolutePath();
                } catch (Exception ex) {
                    return null;
                }
            };
        }
        final String[] p = src.split("\\|", 3);
        if (p[0].equals("dir") && p.length > 1) {
            java.io.File[] all = new java.io.File(p[1]).listFiles();
            final java.util.List<java.io.File> pool = new java.util.ArrayList<java.io.File>();
            if (all != null) for (java.io.File f : all) if (f.isFile() && PICTURE.matcher(f.getName()).matches()) pool.add(f);
            note(app, pool.isEmpty() ? "Randomize: no pictures in " + sourceLabel(src) + "; the file itself is used" : "Randomize: each reference a random one of " + pool.size() + " pictures in " + sourceLabel(src));
            if (pool.isEmpty()) return null;
            return () -> {
                java.io.File f = pool.get(random.nextInt(pool.size()));
                randomRefSaid = f.getName();
                return f.getAbsolutePath();
            };
        }
        if (p[0].equals("tree") && p.length == 3) {
            final android.net.Uri tree = android.net.Uri.parse(p[1]);
            final java.util.List<String[]> pool = new java.util.ArrayList<String[]>();
            try (android.database.Cursor c = app.getContentResolver().query(android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, p[2]),
                new String[] {android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID, android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                while (c != null && c.moveToNext()) {
                    String name = c.getString(1);
                    if (name != null && PICTURE.matcher(name).matches()) pool.add(new String[] {c.getString(0), name});
                }
            } catch (Exception ex) {
                note(app, "Randomize: " + sourceLabel(src) + " could not be read (" + ex.getMessage() + "); the file itself is used");
                return null;
            }
            note(app, pool.isEmpty() ? "Randomize: no pictures in " + sourceLabel(src) + "; the file itself is used" : "Randomize: each reference a random one of " + pool.size() + " pictures in " + sourceLabel(src));
            if (pool.isEmpty()) return null;
            return () -> {
                String[] d = pool.get(random.nextInt(pool.size()));
                java.io.File to = new java.io.File(dir, d[1].replaceAll("[\\\\/:*?\"<>|]", "_"));
                try (java.io.InputStream in = app.getContentResolver().openInputStream(android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, d[0]))) {
                    if (in == null) return null;
                    java.nio.file.Files.copy(in, to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    randomRefSaid = d[1];
                    return to.getAbsolutePath();
                } catch (Exception ex) {
                    return null;
                }
            };
        }
        return null;
    }

    /** The Output folder row when none is picked. */
    static final String NO_OUTDIR = "(none: the program's own folder)";

    /** The Output folder set in an Autosend window (Use ticked), or null: the program's own. */
    static String outdirOf(MainActivity app, String programKey) {
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        String d = prefs.getString(programKey + "-outdir", "");
        return prefs.getBoolean(programKey + "-outdir-on", false) && !d.isEmpty() ? d : null;
    }

    /** The batch's results into that folder (each run's own folder), when one is set. */
    static void outdirInto(MainActivity app, String programKey, BatchQueue q) {
        String d = outdirOf(app, programKey);
        if (d == null || q == null) return;
        q.outDirs.clear();
        for (int i = 0; i < q.runs.size(); i++) q.outDirs.add(d);
    }

    static String[] extraRef(MainActivity app, String programKey) {
        android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        String path = asPicture(prefs.getString(programKey + "-ref", ""));
        if (!prefs.getBoolean(programKey + "-ref-on", false) || path.isEmpty() || !new java.io.File(path).isFile()) return null;
        return new String[] {path, prefs.getBoolean(programKey + "-swap", false) ? "swap" : ""};
    }

    /** Autosend's ★, G, SC, Recent prompts and Browse sections: SogniChat's sections and groups. */
    static final String CHAT_APP = "SogniChat";

    /** SogniChat's Autosend image: its program and prompt (remembered on their own). */
    static final String CHAT_SEND_KEY = "pk-chat-autosend-program", CHAT_SEND_PROMPT_KEY = "pk-chat-autosend-prompt";

    /** SogniChat's Params' Configure (after Autosend image): the program and prompt its pictures are sent on with. */
    /** Secondary autosend's program and prompt (and its extra reference, under the same key). */
    static final String CHAT_SEND2_KEY = "pk-chat-autosend2-program", CHAT_SEND2_PROMPT_KEY = "pk-chat-autosend2-prompt";

    /** Avatar_Randomizer's Autosend image and Secondary autosend: their own program and prompt (not SogniChat's). */
    static final String RANDOM_SEND_KEY = "pk-random-autosend-program", RANDOM_SEND_PROMPT_KEY = "pk-random-autosend-prompt";
    static final String RANDOM_SEND2_KEY = "pk-random-autosend2-program", RANDOM_SEND2_PROMPT_KEY = "pk-random-autosend2-prompt";

    static void configureRandomSend(MainActivity app) {
        autosendDialog(app, "Avatar_Randomizer \u00b7 " + AutoRender.AUTOSEND + " image \u00b7 Configure", RANDOM_SEND_KEY, RANDOM_SEND_PROMPT_KEY, (program, p) -> app.setNow("Avatar_Randomizer's Autosend image: " + program + (p.isEmpty() ? "" : ", with the prompt set")));
    }

    static void configureRandomSend2(MainActivity app) {
        autosendDialog(app, "Avatar_Randomizer \u00b7 Secondary autosend \u00b7 Configure", RANDOM_SEND2_KEY, RANDOM_SEND2_PROMPT_KEY, (program, p) -> app.setNow("Avatar_Randomizer's Secondary autosend: " + program + (p.isEmpty() ? "" : ", with the prompt set")));
    }

    static void configureChatSend2(MainActivity app) {
        autosendDialog(app, "Secondary autosend \u00b7 Configure", CHAT_SEND2_KEY, CHAT_SEND2_PROMPT_KEY, (program, p) -> app.setNow("Secondary autosend: " + program + (p.isEmpty() ? "" : ", with the prompt set")));
    }

    static void configureChatSend(MainActivity app) {
        autosendDialog(app, AutoRender.AUTOSEND + " image \u00b7 Configure", CHAT_SEND_KEY, CHAT_SEND_PROMPT_KEY, (program, p) -> app.setNow("Autosend image: " + program + (p.isEmpty() ? "" : ", with the prompt set")));
    }

    /** The program list (PyJav's Select program list) and the prompt; both remembered under the keys given; OK hands them on. */
    static void autosendDialog(MainActivity app, String title, String programKey, String promptKey, java.util.function.BiConsumer<String, String> ok) {
        final java.util.List<String> programs = new ArrayList<String>(PyJavRecent.programs(PyJavRecent.load(app.getFilesDir())));
        // (The program set before, though not a recent one now (a chain's step): listed first.)
        String setBefore = app.getSharedPreferences(MainActivity.UI_PREFS, 0).getString(programKey, "");
        if (!setBefore.isEmpty() && !programs.contains(setBefore)) programs.add(0, setBefore);
        if (programs.isEmpty()) {
            autosendAsk = new AlertDialog.Builder(app).setTitle(AutoRender.AUTOSEND)
                .setMessage("PyJav's Select program list is empty. Run a program once (PyJav), and it is listed here.")
                .setPositiveButton("OK", null).show();
            return;
        }
        final android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        final android.widget.Spinner pick = new android.widget.Spinner(app);
        pick.setTag("picture-autosend-program");
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, programs);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        pick.setAdapter(adapter);
        int at = programs.indexOf(prefs.getString(programKey, ""));
        if (at >= 0) pick.setSelection(at);
        final android.widget.EditText prompt = new android.widget.EditText(app);
        prompt.setTag("picture-autosend-prompt");
        prompt.setMinLines(3);
        prompt.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        prompt.setHint("Prompt (left out if the program takes none)");
        prompt.setText(prefs.getString(promptKey, ""));
        LinearLayout box = app.col();
        box.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        box.addView(pick, new LinearLayout.LayoutParams(-1, -2));
        // The prompt's buttons, as a Params prompt has them: ⧉ copy, ⇩ paste, 💾 save as.
        LinearLayout tools = app.row();
        TextView copy = app.outline("\u29c9", false, v -> {
            ((android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("prompt", prompt.getText().toString()));
            app.setNow("Copied the prompt");
        });
        copy.setTag("autosend-copy");
        TextView paste = app.outline("\u21e9", false, v -> {
            android.content.ClipData c = ((android.content.ClipboardManager) app.getSystemService(android.content.Context.CLIPBOARD_SERVICE)).getPrimaryClip();
            if (c != null && c.getItemCount() > 0 && c.getItemAt(0).getText() != null) prompt.setText(c.getItemAt(0).getText());
        });
        paste.setTag("autosend-paste");
        TextView saveAs = app.outline("\uD83D\uDCBE", false, v -> SaveText.save(app, "autosend-prompt.txt", prompt.getText().toString()));
        saveAs.setTag("autosend-save-as");
        for (TextView b : new TextView[] {copy, paste, saveAs}) {
            // (Close together: the row's Variate fits on a phone.)
            b.setPadding(app.dp(10), b.getPaddingTop(), app.dp(10), b.getPaddingBottom());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(3);
            tools.addView(b, lp);
        }
        // A virtual program (Autosend, Autosend2): ★ (a favourite section), G (a section in a group), SC (Section Collection),
        // Browse sections, Save and Recent prompts are its own. A section keeps the prompt, the program, the extra reference and the order.
        final String vp = VirtualPrograms.of(programKey);
        final java.util.List<ProgramParams.Param> promptRow = VirtualPrograms.rows();
        final android.widget.EditText progField = new android.widget.EditText(app), refField = new android.widget.EditText(app), swapField = new android.widget.EditText(app);
        progField.setText(programs.get(Math.max(0, pick.getSelectedItemPosition())));
        final android.widget.EditText[] promptField = {prompt, progField, refField, swapField};
        for (android.view.View b : PyJavParams.markButtons(app, vp, promptRow, promptField)) tools.addView(b);
        android.widget.Button sc = PyJavParams.clipButton(app, SectionCollection.BUTTON, "autosend-collection");
        sc.setOnClickListener(v -> SectionCollectionScreen.show(app, vp, null));
        tools.addView(sc);
        // Variate: a checkbox and its button (on only when ticked): an alternative prompt, each picture sent with one of the two at random.
        final android.widget.CheckBox variate = new android.widget.CheckBox(app);
        variate.setTag("autosend-variate-on");
        variate.setChecked(prefs.getBoolean(programKey + "-alt-on", false));
        variate.setContentDescription("Variate: each picture with this prompt or the alternative one, at random");
        variate.setPadding(0, 0, 0, 0);
        tools.addView(variate);
        final TextView variateB = app.outline(VARIATE, false, v -> alternativePrompt(app, programKey));
        variateB.setTag("autosend-variate");
        variateB.setPadding(app.dp(10), variateB.getPaddingTop(), app.dp(10), variateB.getPaddingBottom());
        variateB.setEnabled(variate.isChecked());
        variateB.setAlpha(variate.isChecked() ? 1f : 0.4f);
        variate.setOnCheckedChangeListener((b, on) -> {
            variateB.setEnabled(on);
            variateB.setAlpha(on ? 1f : 0.4f);
        });
        tools.addView(variateB);
        tools.setPadding(0, app.dp(6), 0, 0);
        android.widget.HorizontalScrollView toolStrip = new android.widget.HorizontalScrollView(app);
        toolStrip.addView(tools);
        box.addView(toolStrip);
        box.addView(prompt, new LinearLayout.LayoutParams(-1, -2));
        // Under the prompt: Recent prompts and Browse sections (SogniChat's).
        LinearLayout under = app.row();
        TextView recentP = app.outline(PromptHistory.RECENT + " \u25be", false, v -> {
            final java.util.List<String> got = PromptHistory.recent(app.getFilesDir(), vp);
            if (got.isEmpty()) {
                app.setNow("No prompts used with " + vp + " yet");
                return;
            }
            String[] rows = new String[got.size()];
            for (int k = 0; k < rows.length; k++) rows[k] = PromptHistory.label(got.get(k));
            new AlertDialog.Builder(app).setTitle(PromptHistory.RECENT + " \u00b7 " + vp).setItems(rows, (d, w) -> prompt.setText(got.get(w))).setNegativeButton("Cancel", null).show();
        });
        recentP.setTag("autosend-recent-prompts");
        TextView browseS = app.outline(SogniSections.BROWSE, false, v -> PyJavParams.browseSections(app, vp, promptRow, promptField));
        browseS.setTag("autosend-browse-sections");
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(-2, -2);
        ulp.rightMargin = app.dp(6);
        under.addView(recentP, ulp);
        under.addView(browseS);
        under.setPadding(0, app.dp(4), 0, app.dp(4));
        box.addView(under);
        // Use extra Reference file: Choose file, Browse DB, Clear; the file is Reference file 2 (Swap order: 1, the picture 2).
        final android.widget.CheckBox useRef = new android.widget.CheckBox(app);
        useRef.setText("Use extra Reference file");
        useRef.setTag("autosend-ref-on");
        useRef.setChecked(prefs.getBoolean(programKey + "-ref-on", false));
        box.addView(useRef);
        // Randomize: each picture's reference a random picture from where the file was picked (its folder, Reference or Result files).
        final android.widget.CheckBox randomRef = new android.widget.CheckBox(app);
        randomRef.setText("Randomize: a random picture from where the file was picked, for each picture sent");
        randomRef.setTag("autosend-ref-random");
        randomRef.setChecked(prefs.getBoolean(programKey + "-ref-random", false));
        box.addView(randomRef);
        final TextView randomFrom = app.text("", 12, false);
        randomFrom.setTag("autosend-ref-random-from");
        box.addView(randomFrom);
        final Runnable[] randomLine = {null};
        final String[] ref = {prefs.getString(programKey + "-ref", "")};
        final TextView refName = app.text(ref[0].isEmpty() ? "(no file)" : new java.io.File(ref[0]).getName(), 12, false);
        refName.setTag("autosend-ref-name");
        // Where the file was picked (Randomize's source): "db-ref", "db-result", "tree|<tree>|<document>" or "dir|<path>"; "": not known.
        final String[] refSrc = {prefs.getString(programKey + "-ref-src", "")};
        final String[] srcNext = {null};
        final boolean[] byTook = {false};
        final java.util.function.BiConsumer<String, java.io.File> took = (n, f) -> {
            if (srcNext[0] != null) refSrc[0] = srcNext[0];
            srcNext[0] = null;
            byTook[0] = true;
            // Kept in Pulsekit's own folder (the input folder is emptied by runs).
            try {
                java.io.File dir = new java.io.File(app.getFilesDir(), "autosend-ref");
                dir.mkdirs();
                java.io.File to = new java.io.File(dir, n.replaceAll("[\\\\/:*?\"<>|]", "_"));
                java.nio.file.Files.copy(f.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                ref[0] = to.getAbsolutePath();
            } catch (Exception ex) {
                ref[0] = f.getAbsolutePath();
            }
            // A video: its first frame is the reference (a program, Preview and Crop take a picture).
            ref[0] = asPicture(ref[0]);
            refName.setText(n + (FirstFrames.video(n) ? " (first frame)" : ""));
            useRef.setChecked(true);
        };
        LinearLayout refRow = app.row();
        TextView choose = app.outline("Choose file", false, v -> MediaBrowser.choose(app, (n, f) -> {
            srcNext[0] = sourceOfPicked(f);
            took.accept(n, f);
        }, null));
        choose.setTag("autosend-ref-choose");
        TextView db = app.outline("Browse DB", false, v -> RefBrowser.browse(app, null, (n, f) -> {
            srcNext[0] = RefBrowser.lastPickResults ? SRC_RESULTS : SRC_REFS;
            took.accept(n, f);
        }));
        db.setTag("autosend-ref-db");
        TextView clear = app.outline("Clear", false, v -> {
            ref[0] = "";
            refSrc[0] = "";
            byTook[0] = true;
            refName.setText("(no file)");
        });
        clear.setTag("autosend-ref-clear");
        for (TextView b : new TextView[] {choose, db, clear}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(6);
            refRow.addView(b, lp);
        }
        box.addView(refRow);
        box.addView(refName);
        // Preview (with Crop in it), Crop and Recent: as a Params picture row has them.
        LinearLayout refMore = app.row();
        final Runnable cropRef = () -> {
            if (ref[0].isEmpty()) return;
            PyJavParams.cropPicture(app, ref[0], (cn, cf) -> took.accept(cn, cf));
        };
        TextView preview = app.outline("Preview", false, v -> {
            if (!ref[0].isEmpty()) PyJavParams.previewPicture(app, ref[0], null, cropRef);
        });
        preview.setTag("autosend-ref-preview");
        TextView crop = app.outline(CropBox.CROP_ROW, false, v -> cropRef.run());
        crop.setTag("autosend-ref-crop");
        TextView recentR = app.outline(RecentRefs.RECENT, false, v -> PyJavParams.recentRefs(app, ref, 0, refName));
        recentR.setTag("autosend-ref-recent");
        for (TextView b : new TextView[] {preview, crop, recentR}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(6);
            refMore.addView(b, lp);
        }
        box.addView(refMore);
        // (A recent picture picked: the extra reference is used.)
        refName.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
                if (!ref[0].isEmpty()) useRef.setChecked(true);
                // (Recent: where it came from is not known.)
                if (!byTook[0]) refSrc[0] = "";
                byTook[0] = false;
                if (randomLine[0] != null) randomLine[0].run();
            }
        });
        final android.widget.CheckBox swap = new android.widget.CheckBox(app);
        swap.setText("Swap order (the file as Reference file 1, the picture as 2)");
        swap.setTag("autosend-swap");
        swap.setChecked(prefs.getBoolean(programKey + "-swap", false));
        box.addView(swap);
        randomLine[0] = () -> randomFrom.setText("Random from: " + sourceLabel(refSrc[0].isEmpty() ? sourceByName(app, ref[0]) : refSrc[0]));
        randomLine[0].run();
        // Output folder (optional): where this autosend's results go (else the program's own folder).
        final String[] outdir = {prefs.getString(programKey + "-outdir", "")};
        final android.widget.CheckBox useOut = new android.widget.CheckBox(app);
        useOut.setText("Output folder for the results (else the program's own)");
        useOut.setTag("autosend-outdir-on");
        useOut.setChecked(prefs.getBoolean(programKey + "-outdir-on", false) && !outdir[0].isEmpty());
        box.addView(useOut);
        final TextView outName = app.text(outdir[0].isEmpty() ? NO_OUTDIR : MediaDir.label(outdir[0]), 13, false);
        outName.setTag("autosend-outdir-name");
        LinearLayout outRow = app.row();
        TextView outBrowse = app.outline("Browse", false, v -> {
            useOut.setChecked(true);
            PyJavParams.browseFolderInto(app, outdir, outName);
        });
        outBrowse.setTag("autosend-outdir-browse");
        TextView outClear = app.outline("Clear", false, v -> {
            outdir[0] = "";
            outName.setText(NO_OUTDIR);
            useOut.setChecked(false);
        });
        outClear.setTag("autosend-outdir-clear");
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-2, -2);
        olp.rightMargin = app.dp(6);
        outRow.addView(outBrowse, olp);
        outRow.addView(outClear, new LinearLayout.LayoutParams(-2, -2));
        box.addView(outRow);
        box.addView(outName);
        // The section's hidden rows kept up with the page, and a section picked (Browse sections, ★, G) put back into it.
        final Runnable toFields = () -> {
            progField.setText(programs.get(Math.max(0, pick.getSelectedItemPosition())));
            refField.setText(useRef.isChecked() ? ref[0] : "");
            swapField.setText(swap.isChecked() ? "yes" : "");
        };
        toFields.run();
        useRef.setOnCheckedChangeListener((b, on) -> refField.setText(on ? ref[0] : ""));
        swap.setOnCheckedChangeListener((b, on) -> swapField.setText(on ? "yes" : ""));
        pick.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                progField.setText(programs.get(position));
            }

            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        progField.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
                int at = programs.indexOf(e.toString().trim());
                if (at >= 0 && at != pick.getSelectedItemPosition()) pick.setSelection(at);
            }
        });
        refField.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
                String r = e.toString().trim();
                if (r.isEmpty() || r.equals(ref[0])) return;
                ref[0] = r;
                refName.setText(new java.io.File(r).getName());
                useRef.setChecked(true);
            }
        });
        swapField.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
                boolean on = e.toString().trim().length() > 0;
                if (on != swap.isChecked()) swap.setChecked(on);
            }
        });
        android.widget.ScrollView sv = new android.widget.ScrollView(app);
        sv.addView(box);
        // Save (bottom left): the settings kept, nothing run; Export: written into a file.
        final Runnable keep = () -> prefs.edit().putString(programKey, programs.get(Math.max(0, pick.getSelectedItemPosition()))).putString(promptKey, prompt.getText().toString().trim())
            .putBoolean(programKey + "-ref-on", useRef.isChecked()).putString(programKey + "-ref", ref[0]).putBoolean(programKey + "-swap", swap.isChecked())
            .putBoolean(programKey + "-outdir-on", useOut.isChecked() && !outdir[0].isEmpty()).putString(programKey + "-outdir", outdir[0])
            .putBoolean(programKey + "-ref-random", randomRef.isChecked()).putString(programKey + "-ref-src", refSrc[0])
            .putBoolean(programKey + "-alt-on", variate.isChecked()).apply();
        autosendAsk = new AlertDialog.Builder(app).setTitle(title).setView(sv)
            .setPositiveButton("OK", (d, w) -> {
                keep.run();
                PromptHistory.add(app.getFilesDir(), vp, prompt.getText().toString().trim());
                ok.accept(programs.get(Math.max(0, pick.getSelectedItemPosition())), prompt.getText().toString().trim());
            })
            .setNeutralButton("Save", null)
            .setNegativeButton("Cancel", null).create();
        autosendAsk.setOnShowListener(d -> {
            android.widget.Button saveB = autosendAsk.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (saveB == null) return;
            // Save: the settings kept, and the prompt (with the program and the reference) saved as the virtual program's section; the window stays.
            saveB.setTag("autosend-save");
            saveB.setOnClickListener(v -> {
                keep.run();
                toFields.run();
                PromptHistory.add(app.getFilesDir(), vp, prompt.getText().toString().trim());
                PyJavParams.saveSection(app, vp, promptRow, promptField);
            });
            if (!(saveB.getParent() instanceof android.view.ViewGroup)) return;
            android.widget.Button export = new android.widget.Button(app, null, android.R.attr.buttonBarButtonStyle);
            export.setText(ParamsClip.EXPORT);
            export.setTag("autosend-export");
            export.setOnClickListener(v -> SaveText.save(app, "autosend-settings.txt", "Program: " + programs.get(Math.max(0, pick.getSelectedItemPosition())) + "\nPrompt: " + prompt.getText().toString().trim()
                + "\nExtra reference: " + (useRef.isChecked() && !ref[0].isEmpty() ? ref[0] : "(none)") + "\nSwap order: " + (swap.isChecked() ? "yes" : "no") + "\n"));
            android.view.ViewGroup bar = (android.view.ViewGroup) saveB.getParent();
            bar.addView(export, bar.indexOfChild(saveB) + 1);
        });
        autosendAsk.show();
    }

    /** Clean up skin: the picture to SogniPedit with the cleanup prompt, run in the background; Picture ready shows what it made. */
    static void cleanUp(MainActivity app, String name, byte[] png, boolean people) {
        try {
            java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.File in = new java.io.File(dir, name.replaceAll("[\\\\/:*?\"<>|]", "_"));
            java.nio.file.Files.write(in.toPath(), png);
            if (app.pyJav != null) app.pyJav.pkCleanUp(name, in.getAbsolutePath(), people);
        } catch (Exception ex) {
            app.setNow("Could not hand " + name + " to SogniPedit: " + ex.getMessage());
        }
    }

    /** The long press's Upscale: ImageUpscaler with the picture (its Params open). */
    static final String UPSCALE = "Upscale";

    static void upscale(MainActivity app, String name, byte[] png) {
        try {
            if (last != null && last.isShowing()) last.dismiss();
            java.io.File dir = new java.io.File(app.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.File in = new java.io.File(dir, name.replaceAll("[\\\\/:*?\"<>|]", "_"));
            java.nio.file.Files.write(in.toPath(), png);
            app.openKitView("py");
            app.programMenus.selectProgram("Java", "ImageUpscaler.java");
            app.pyJav.pkUseInputPath(in.getAbsolutePath());
            app.pyJav.pkOpenParams();
        } catch (Exception ex) {
            app.setNow("Could not hand " + name + " to ImageUpscaler: " + ex.getMessage());
        }
    }

    /** The batch log's Previous and Next for the next preview (consumed by it), or null. */
    static Runnable[] navNext;
    /** The batch log's Go to for the next preview (consumed by it; given the preview to close), or null. */
    static java.util.function.Consumer<android.app.Dialog> goNext;

    /** Previous and Next above the preview (navNext's), closing it first; none when not given. */
    static void navRow(MainActivity app, LinearLayout col, final android.app.Dialog[] self) {
        final Runnable[] nav0 = navNext;
        navNext = null;
        final java.util.function.Consumer<android.app.Dialog> go = goNext;
        goNext = null;
        if (nav0 == null && go == null) return;
        final Runnable[] nav = nav0 != null ? nav0 : new Runnable[3];
        LinearLayout row = app.row();
        row.setPadding(0, 0, 0, app.dp(6));
        // Short words: the row fits on a phone (six buttons at most).
        TextView prev = app.pill("\u25c0 Prev", false, v -> {
            if (self[0] != null) self[0].dismiss();
            nav[0].run();
        });
        prev.setTag("preview:previous");
        prev.setEnabled(nav[0] != null);
        TextView next = app.pill("Next \u25b6", false, v -> {
            if (self[0] != null) self[0].dismiss();
            nav[1].run();
        });
        next.setTag("preview:next");
        next.setEnabled(nav[1] != null);
        if (nav[0] == null) prev.setAlpha(0.4f);
        if (nav[1] == null) next.setAlpha(0.4f);
        // Text: the answer it was made from (its run line in the batch log).
        // (With Img and Txt to Avatar editor: a menu, Open text first.)
        TextView text = app.pill("Text", false, v -> {
            if (nav.length > 5 && nav[5] != null) {
                textMenu = new AlertDialog.Builder(app).setItems(new String[] {OPEN_TEXT, IMG_TXT}, (d, w) -> {
                    if (self[0] != null) self[0].dismiss();
                    nav[w == 0 ? 2 : 5].run();
                }).setNegativeButton("Cancel", null).show();
                return;
            }
            if (self[0] != null) self[0].dismiss();
            nav[2].run();
        });
        text.setTag("preview:text");
        java.util.List<TextView> shown = new java.util.ArrayList<TextView>();
        if (nav[0] != null || nav[1] != null) {
            shown.add(prev);
            shown.add(next);
        }
        if (nav.length > 2 && nav[2] != null) shown.add(text);
        // Input image and Input text: the picture this one was made from, and its text (maybe in an earlier batch's log).
        if (nav.length > 4 && nav[3] != null) {
            TextView inImg = app.pill("Inp.im.", false, v -> {
                if (self[0] != null) self[0].dismiss();
                nav[3].run();
            });
            inImg.setTag("preview:input-image");
            shown.add(inImg);
            TextView inTxt = app.pill("Inp.txt", false, v -> {
                if (self[0] != null) self[0].dismiss();
                nav[4].run();
            });
            inTxt.setTag("preview:input-text");
            shown.add(inTxt);
        }
        // Go to: another picture of the batch log by its number (76: Testi_76.png).
        // (Only when the log has another picture or video: Previous or Next.)
        if (go != null && (nav[0] != null || nav[1] != null)) {
            TextView goTo = app.pill(LogsScreen.GO_TO, false, v -> go.accept(self[0]));
            goTo.setTag("preview:go");
            shown.add(goTo);
        }
        for (TextView b : shown) {
            // One line each, a little smaller and narrower when there are many (no word broken over lines).
            b.setSingleLine(true);
            if (shown.size() > 4) {
                b.setTextSize(12);
                b.setPadding(app.dp(4), app.dp(7), app.dp(4), app.dp(7));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(app.dp(2), 0, app.dp(2), 0);
            row.addView(b, lp);
        }
        col.addView(row);
    }

    /**
     * Picture ready's crop: Save as… into Download (or the program files folder), Process as a
     * reference (Picture ready closes; the crop into another program), Upscale (ImageUpscaler).
     */
    static final class Cropped implements CropLayer.Actions, CropLayer.Processes {
        final MainActivity app;
        final byte[] bytes;
        final RefImages.From from;

        Cropped(MainActivity app, byte[] bytes) {
            this(app, bytes, null);
        }

        Cropped(MainActivity app, byte[] bytes, RefImages.From from) {
            this.app = app;
            this.bytes = bytes;
            this.from = from;
        }

        public Bitmap cut(CropBox at) throws Exception {
            return CropLayer.cutBytes(this.bytes, at);
        }

        public String save(String name, byte[] png) throws Exception {
            String where = ArtJava.publish(this.app, name, png);
            if (where == null) throw new java.io.IOException("Download takes no file named " + name);
            return "Saved the crop as " + where;
        }

        public void process(String name, byte[] png) {
            if (last != null) last.dismiss();
            RefImages.process(this.app, name, png, this.from);
        }

        public void upscale(String name, byte[] png) throws Exception {
            if (last != null) last.dismiss();
            java.io.File dir = new java.io.File(this.app.getCacheDir(), "pyjav-in");
            if (!dir.isDirectory()) dir.mkdirs();
            java.io.File in = new java.io.File(dir, name.replaceAll("[\\\\/:*?\"<>|]", "_"));
            java.io.FileOutputStream out = new java.io.FileOutputStream(in);
            try {
                out.write(png);
            } finally {
                out.close();
            }
            // Off the screen (as Clean up and Edit): ImageUpscaler with its Params as they are; Picture ready shows the picture made.
            this.app.pyJav.pkUpscale(name, in.getAbsolutePath());
        }
    }

    /** The dialog shown last (closed when a picture goes on to Process as a reference), and a picture's long press menu. */
    static AlertDialog last;

    /** The run or batch over: an open Picture ready's or Video ready's Stop run hidden (nothing is left to stop). */
    static void runOver(MainActivity app) {
        if (app.pyJav != null && app.pyJav.pkMultiRunning()) return;
        for (AlertDialog d : new AlertDialog[] {last, VideoOffer.lastReady}) {
            if (d == null || !d.isShowing()) continue;
            android.widget.Button b = d.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (b != null && BatchQueue.STOP_RUN.contentEquals(b.getText())) b.setVisibility(android.view.View.GONE);
        }
    }
    static AlertDialog menu;

    private static PromptVault vault(MainActivity app) {
        try {
            return PromptVault.open(app.getFilesDir());
        } catch (Exception ex) {
            return null;
        }
    }

    /** A run's file among the favourites (by its name and size). */
    static boolean isFavourite(MainActivity app, String name, long size) {
        FileFavourites.load(app.getFilesDir());
        return MarkFile.isFavourite(name, size);
    }

    static void toggleFavourite(MainActivity app, String name, long size) {
        FileFavourites.load(app.getFilesDir());
        boolean now = MarkFile.toggleFavourite(vault(app), name, size);
        app.setNow(name + (now ? " added to favourites" : " taken out of favourites"));
    }

    static String[] groupKeys(MainActivity app, String name, long size) {
        FileGroups.load(app.getFilesDir());
        return MarkFile.groupKeys(vault(app), name, size);
    }

    /** The picture at about `max` pixels wide at most, read at a smaller size first when it is big. */
    static Bitmap decode(byte[] data, int max) {
        try {
            BitmapFactory.Options size = new BitmapFactory.Options();
            size.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, size);
            BitmapFactory.Options read = new BitmapFactory.Options();
            read.inSampleSize = 1;
            while (size.outWidth / (read.inSampleSize * 2) >= Math.max(1, max)) read.inSampleSize *= 2;
            return BitmapFactory.decodeByteArray(data, 0, data.length, read);
        } catch (Throwable ex) {
            return null;
        }
    }
}
