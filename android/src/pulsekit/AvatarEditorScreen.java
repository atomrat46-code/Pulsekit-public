package pulsekit;

import android.app.AlertDialog;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Utils > Avatar browser / editor: a profile's Avatar and Action sections (each its text and its picture's
 * thumbnail; Render makes the picture when there is none, Picture… takes one), Entity Selector, Cut into model,
 * Add to avatars and Search; Include background files (a Background button) and Include autosend images (an
 * Autosend img button). Save puts it in the editor's own database, Save as writes the profile into a file,
 * Import and Export take and give the database as a zip. A thumbnail opens its full-size original (gone: Browse
 * for it, or Cancel). The database is read and written off the screen's thread.
 */
final class AvatarEditorScreen {
    private AvatarEditorScreen() {
    }

    /** The window, the profile in it, and what it said last (the tests). */
    static AlertDialog last, searchWin, sideWin, missingAsk;
    static AvatarDb.Entry shown;
    static volatile String said = "";
    /** Render: the profile and the kind its picture is for, while SogniPadd renders it. */
    static AvatarDb.Entry waitingEntry;
    static String waitingKind;
    /** The page's fields (null when the window is not up). */
    static EditText nameField;
    static final java.util.Map<String, EditText> TEXTS = new java.util.HashMap<String, EditText>();
    static final java.util.Map<String, ImageView> THUMBS = new java.util.HashMap<String, ImageView>();
    static CheckBox withBackground, withAutosend;

    static void init(MainActivity app) {
        if (AvatarDb.dir == null) AvatarDb.dir = new java.io.File(new java.io.File(app.getFilesDir(), "sogni"), "avatar-db");
    }

    static void say(MainActivity app, String s) {
        said = s;
        app.setNow(s);
        android.widget.Toast.makeText(app, s, 0).show();
    }

    /** The editor with `e` (null: an empty profile). */
    static void show(final MainActivity app, AvatarDb.Entry e) {
        init(app);
        if (last != null && last.isShowing()) last.dismiss();
        final AvatarDb.Entry entry = e == null ? new AvatarDb.Entry() : e;
        shown = entry;
        TEXTS.clear();
        THUMBS.clear();
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(6), app.dp(12), app.dp(6));
        nameField = new EditText(app);
        nameField.setHint("Profile name");
        nameField.setSingleLine(true);
        nameField.setText(entry.name);
        nameField.setTag("avatar-editor-name");
        col.addView(nameField);
        // Search and Saved: the database's profiles (Saved lists them all).
        LinearLayout top = app.row();
        TextView search = app.outline("🔍 Search", false, v -> search(app, ""));
        search.setTag("avatar-editor-search");
        TextView saved = app.outline("Saved ▾", false, v -> results(app, AvatarDb.all(), "Saved profiles"));
        saved.setTag("avatar-editor-saved");
        final TextView star = app.outline(entry.favourite ? "★" : "☆", false, null);
        star.setTag("avatar-editor-favourite");
        star.setOnClickListener(v -> {
            entry.favourite = !entry.favourite;
            star.setText(entry.favourite ? "★" : "☆");
        });
        for (TextView b : new TextView[] {search, saved, star}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(6);
            top.addView(b, lp);
        }
        col.addView(top);
        section(app, col, entry, "avatar", "Avatar");
        section(app, col, entry, "action", "Action");
        // Include background files / autosend images: a button each, opening them in a window of their own.
        withBackground = new CheckBox(app);
        withBackground.setText("Include background files");
        withBackground.setTag("avatar-editor-with-background");
        withBackground.setChecked(!entry.get("background").isEmpty() || entry.thumb.containsKey("background"));
        col.addView(withBackground);
        final TextView bg = app.outline("Background", false, v -> side(app, entry, "background"));
        bg.setTag("avatar-editor-background");
        col.addView(bg);
        withAutosend = new CheckBox(app);
        withAutosend.setText("Include autosend images");
        withAutosend.setTag("avatar-editor-with-autosend");
        withAutosend.setChecked(!entry.autosend.isEmpty());
        col.addView(withAutosend);
        final TextView auto = app.outline("Autosend img", false, v -> autosend(app, entry));
        auto.setTag("avatar-editor-autosend");
        col.addView(auto);
        bg.setVisibility(withBackground.isChecked() ? 0 : 8);
        auto.setVisibility(withAutosend.isChecked() ? 0 : 8);
        withBackground.setOnCheckedChangeListener((b, on) -> bg.setVisibility(on ? 0 : 8));
        withAutosend.setOnCheckedChangeListener((b, on) -> auto.setVisibility(on ? 0 : 8));
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        last = new AlertDialog.Builder(app).setTitle(AvatarDb.TITLE).setView(sv)
            .setPositiveButton("Save", null)
            .setNeutralButton("Save as", null)
            .setNegativeButton("Close", null).create();
        last.setOnShowListener(d -> {
            android.widget.Button save = last.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setTag("avatar-editor-save");
            save.setOnClickListener(v -> save(app, entry));
            android.widget.Button saveAs = last.getButton(AlertDialog.BUTTON_NEUTRAL);
            saveAs.setTag("avatar-editor-save-as");
            saveAs.setOnClickListener(v -> {
                take(entry);
                String n = entry.name.isEmpty() ? "avatar" : entry.name.replaceAll("[\\\\/:*?\"<>|]", "_");
                SaveText.save(app, n + AvatarDb.PROFILE_EXT, AvatarDb.profile(entry));
            });
            if (!(saveAs.getParent() instanceof android.view.ViewGroup)) return;
            android.view.ViewGroup bar = (android.view.ViewGroup) saveAs.getParent();
            android.widget.Button imp = new android.widget.Button(app, null, android.R.attr.buttonBarButtonStyle);
            imp.setText("Import");
            imp.setTag("avatar-editor-import");
            imp.setOnClickListener(v -> MediaBrowser.choose(app, (n, f) -> importFile(app, f), null));
            android.widget.Button exp = new android.widget.Button(app, null, android.R.attr.buttonBarButtonStyle);
            exp.setText("Export");
            exp.setTag("avatar-editor-export");
            exp.setOnClickListener(v -> export(app));
            bar.addView(imp, bar.indexOfChild(saveAs) + 1);
            bar.addView(exp, bar.indexOfChild(imp) + 1);
        });
        last.show();
    }

    /** A section: its heading, thumbnail (Render, Picture…), text, and the text's tools. */
    static void section(final MainActivity app, LinearLayout col, final AvatarDb.Entry entry, final String kind, String title) {
        TextView head = app.text(title, 15, true);
        head.setPadding(0, app.dp(10), 0, app.dp(2));
        col.addView(head);
        LinearLayout row = app.row();
        final ImageView iv = new ImageView(app);
        iv.setTag("avatar-editor-thumb:" + kind);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackgroundColor(0xFF2A2A2A);
        THUMBS.put(kind, iv);
        setThumb(iv, entry.thumb.get(kind));
        iv.setOnClickListener(v -> openOriginal(app, entry, kind));
        row.addView(iv, new LinearLayout.LayoutParams(app.dp(96), app.dp(96)));
        LinearLayout side = app.col();
        side.setPadding(app.dp(8), 0, 0, 0);
        TextView render = app.outline("Render", false, v -> render(app, entry, kind));
        render.setTag("avatar-editor-render:" + kind);
        TextView pic = app.outline("Picture…", false, v -> MediaBrowser.choose(app, (n, f) -> attach(app, entry, kind, f.getAbsolutePath()), null));
        pic.setTag("avatar-editor-picture:" + kind);
        side.addView(render);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
        pl.topMargin = app.dp(6);
        side.addView(pic, pl);
        row.addView(side);
        col.addView(row);
        final EditText t = new EditText(app);
        t.setTag("avatar-editor-text:" + kind);
        t.setText(entry.get(kind));
        t.setTextSize(13);
        t.setMinLines(4);
        t.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        t.setHint(title + " text");
        TEXTS.put(kind, t);
        col.addView(t, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout tools = app.row();
        final String[] base = {null};
        final java.util.Set<Integer> off = new java.util.HashSet<Integer>();
        TextView ent = app.outline(LogsScreen.ENTITY_SELECTOR, false, v -> {
            if (base[0] == null) base[0] = t.getText().toString();
            LogsScreen.entitySelector(app, base[0], off, t);
        });
        ent.setTag("avatar-editor-entities:" + kind);
        TextView cut = app.outline(AnswerParts.CUT_INTO_MODEL, false, v -> LogsScreen.cutIntoModel(app, (entry.name.isEmpty() ? title : entry.name) + "_" + title + ".txt", t.getText().toString()));
        cut.setTag("avatar-editor-cut:" + kind);
        TextView add = app.outline("Add to avatars", false, v -> {
            String o = entry.orig.get(kind);
            if (o == null || !new java.io.File(o).isFile()) {
                say(app, "No picture for the " + kind + " yet: Render or Picture… first");
                return;
            }
            CollectionsScreen.addToAvatars(app, MediaCollections.KIND_FILE, o, new java.io.File(o).getName(), new java.io.File(o).length());
        });
        add.setTag("avatar-editor-add-avatars:" + kind);
        for (TextView b : new TextView[] {ent, cut, add}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = app.dp(6);
            tools.addView(b, lp);
        }
        android.widget.HorizontalScrollView strip = new android.widget.HorizontalScrollView(app);
        strip.addView(tools);
        col.addView(strip);
    }

    static void setThumb(ImageView iv, String name) {
        java.io.File f = AvatarDb.thumbFile(name);
        if (f == null) {
            iv.setImageDrawable(null);
            return;
        }
        iv.setImageBitmap(android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath()));
    }

    /** The page's fields into the profile. */
    static void take(AvatarDb.Entry e) {
        if (nameField != null) e.name = nameField.getText().toString().trim();
        for (java.util.Map.Entry<String, EditText> t : TEXTS.entrySet()) e.text.put(t.getKey(), t.getValue().getText().toString());
    }

    /** A picture taken as the kind's: its thumbnail kept (made off the screen's thread), linked to the original. */
    static void attach(final MainActivity app, final AvatarDb.Entry e, final String kind, final String path) {
        new Thread(() -> {
            byte[] jpg = Thumbs.thumb(path, 256);
            String name = null;
            try {
                if (jpg != null) name = AvatarDb.keepThumb(path, jpg);
            } catch (Exception ignored) {
                // said below
            }
            final String n = name;
            app.runOnUiThread(() -> {
                if (n == null) {
                    say(app, "Could not make a thumbnail of " + new java.io.File(path).getName());
                    return;
                }
                if ("autosend".equals(kind)) e.autosend.add(new String[] {n, path});
                else {
                    e.thumb.put(kind, n);
                    e.orig.put(kind, path);
                    ImageView iv = THUMBS.get(kind);
                    if (iv != null && e == shown) setThumb(iv, n);
                }
                say(app, "The " + kind + "'s picture: " + new java.io.File(path).getName());
            });
        }, "pulsekit-avatar-thumb").start();
    }

    /** A thumbnail tapped: its full-size original; gone, Browse for it or Cancel. */
    static void openOriginal(final MainActivity app, final AvatarDb.Entry e, final String kind) {
        String o = "autosend".equals(kind) ? null : e.orig.get(kind);
        if (o == null && e.thumb.get(kind) == null) {
            say(app, "No picture for the " + kind + " yet: Render or Picture…");
            return;
        }
        if (o != null && new java.io.File(o).isFile()) {
            LogsScreen.preview(app, new java.io.File(o).getName(), o);
            return;
        }
        missingAsk = new AlertDialog.Builder(app).setTitle("Original not found").setMessage("The full-size picture" + (o == null ? "" : " " + o) + " is no longer there. Browse for it?")
            .setPositiveButton("Browse", (d, w) -> MediaBrowser.choose(app, (n, f) -> {
                e.orig.put(kind, f.getAbsolutePath());
                LogsScreen.preview(app, n, f.getAbsolutePath());
            }, null)).setNegativeButton("Cancel", null).show();
    }

    /** Render: the kind's text rendered by SogniPadd (off the screen); its picture becomes the kind's (a thumbnail of it). */
    static void render(MainActivity app, AvatarDb.Entry e, String kind) {
        EditText t = TEXTS.get(kind);
        String text = t == null ? e.get(kind) : t.getText().toString();
        if (text.trim().isEmpty()) {
            say(app, "Nothing to render: the " + kind + " text is empty");
            return;
        }
        waitingEntry = e;
        waitingKind = kind;
        LogsScreen.testRender(app, (e.name.isEmpty() ? "Avatar" : e.name) + "_" + kind, text);
    }

    /** A silent run's pictures (PyJav): the first one the waiting Render's (its thumbnail made). True when it was taken. */
    static boolean rendered(MainActivity app, java.util.List<String> made) {
        if (waitingEntry == null || made == null) return false;
        for (String p : made) {
            if (!Chains.usable(p)) continue;
            AvatarDb.Entry e = waitingEntry;
            String kind = waitingKind;
            waitingEntry = null;
            waitingKind = null;
            attach(app, e, kind, p);
            return true;
        }
        return false;
    }

    /** Save: into the editor's database (off the screen's thread). */
    static void save(final MainActivity app, final AvatarDb.Entry e) {
        take(e);
        if (withBackground != null && !withBackground.isChecked()) {
            e.text.remove("background");
            e.thumb.remove("background");
            e.orig.remove("background");
        }
        if (withAutosend != null && !withAutosend.isChecked()) e.autosend.clear();
        if (e.type == null || e.type.isEmpty()) e.type = "avatar";
        final AvatarDb.Entry copy = e.copy();
        new Thread(() -> {
            String s;
            try {
                AvatarDb.Entry kept = AvatarDb.save(copy);
                e.id = kept.id;
                s = "Saved " + (kept.name.isEmpty() ? "the profile" : kept.name) + " in the Avatar editor's database (" + AvatarDb.all().size() + " profiles)";
            } catch (Exception ex) {
                s = "Could not save: " + ex.getMessage();
            }
            final String m = s;
            app.runOnUiThread(() -> say(app, m));
        }, "pulsekit-avatar-save").start();
    }

    /** Background (or its window): the background's text and thumbnail, editable, Picture… and Render. */
    static void side(final MainActivity app, final AvatarDb.Entry e, final String kind) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(6), app.dp(12), app.dp(6));
        final ImageView iv = new ImageView(app);
        iv.setTag("avatar-editor-thumb:" + kind);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        setThumb(iv, e.thumb.get(kind));
        THUMBS.put(kind, iv);
        iv.setOnClickListener(v -> openOriginal(app, e, kind));
        col.addView(iv, new LinearLayout.LayoutParams(-1, app.dp(160)));
        LinearLayout row = app.row();
        TextView render = app.outline("Render", false, v -> {
            e.text.put(kind, ((EditText) col.findViewWithTag("avatar-editor-side-text")).getText().toString());
            render(app, e, kind);
        });
        render.setTag("avatar-editor-render:" + kind);
        TextView pic = app.outline("Picture…", false, v -> MediaBrowser.choose(app, (n, f) -> attach(app, e, kind, f.getAbsolutePath()), null));
        pic.setTag("avatar-editor-picture:" + kind);
        row.addView(render);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
        pl.leftMargin = app.dp(6);
        row.addView(pic, pl);
        col.addView(row);
        final EditText t = new EditText(app);
        t.setTag("avatar-editor-side-text");
        t.setText(e.get(kind));
        t.setTextSize(13);
        t.setMinLines(4);
        t.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        col.addView(t, new LinearLayout.LayoutParams(-1, -2));
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        sideWin = new AlertDialog.Builder(app).setTitle("Background").setView(sv).setPositiveButton("OK", (d, w) -> e.text.put(kind, t.getText().toString()))
            .setNegativeButton("Cancel", null).show();
    }

    /** Autosend img: the profile's autosend pictures' thumbnails (a tap: the original); Picture… adds one. */
    static void autosend(final MainActivity app, final AvatarDb.Entry e) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(6), app.dp(12), app.dp(6));
        if (e.autosend.isEmpty()) col.addView(app.text("No autosend pictures yet: Picture… adds one.", 13, false));
        for (final String[] a : e.autosend) {
            LinearLayout r = app.row();
            ImageView iv = new ImageView(app);
            setThumb(iv, a[0]);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            r.addView(iv, new LinearLayout.LayoutParams(app.dp(64), app.dp(64)));
            TextView n = app.text(new java.io.File(a[1]).getName() + (FirstFrames.video(a[1]) ? " (video: its first frame)" : ""), 13, false);
            n.setPadding(app.dp(8), 0, 0, 0);
            r.addView(n);
            r.setOnClickListener(v -> {
                if (new java.io.File(a[1]).isFile()) LogsScreen.preview(app, new java.io.File(a[1]).getName(), a[1]);
                else say(app, "The original " + a[1] + " is no longer there");
            });
            col.addView(r);
        }
        TextView pic = app.outline("Picture…", false, v -> MediaBrowser.choose(app, (n, f) -> attach(app, e, "autosend", f.getAbsolutePath()), null));
        pic.setTag("avatar-editor-picture:autosend");
        col.addView(pic);
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        sideWin = new AlertDialog.Builder(app).setTitle("Autosend images").setView(sv).setPositiveButton("Close", null).show();
    }

    static final String[] TYPES = {"all", "avatar", "action", "random_avatar", "favourites"};

    /** Search: a term (wildcards * ?) and a type; the profiles found in a list. */
    static void search(final MainActivity app, String term) {
        LinearLayout box = app.col();
        box.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        final EditText t = new EditText(app);
        t.setHint("Words in a name or a text (* and ? as wildcards)");
        t.setText(term);
        t.setTag("avatar-search-term");
        box.addView(t);
        final android.widget.Spinner type = new android.widget.Spinner(app);
        type.setTag("avatar-search-type");
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, TYPES);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        type.setAdapter(ad);
        box.addView(type);
        searchWin = new AlertDialog.Builder(app).setTitle("Search profiles").setView(box).setPositiveButton("Search", (d, w) -> {
            final String term0 = t.getText().toString(), type0 = TYPES[Math.max(0, type.getSelectedItemPosition())];
            new Thread(() -> {
                final java.util.List<AvatarDb.Entry> got = AvatarDb.search(term0, type0);
                app.runOnUiThread(() -> results(app, got, "Found: " + got.size()));
            }, "pulsekit-avatar-search").start();
        }).setNegativeButton("Cancel", null).show();
    }

    /** The profiles listed (a thumbnail each); a tap loads one into the editor, a long press marks it a favourite (or not). */
    static AlertDialog resultsWin;

    static void results(final MainActivity app, final java.util.List<AvatarDb.Entry> list, String title) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(6), app.dp(12), app.dp(6));
        if (list.isEmpty()) col.addView(app.text("No profiles.", 14, false));
        for (int i = 0; i < list.size() && i < 300; i++) {
            final AvatarDb.Entry e = list.get(i);
            LinearLayout r = app.row();
            r.setTag("avatar-result:" + i);
            ImageView iv = new ImageView(app);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            String th = e.thumb.containsKey("avatar") ? e.thumb.get("avatar") : e.thumb.get("action");
            if (i < 60) setThumb(iv, th);
            r.addView(iv, new LinearLayout.LayoutParams(app.dp(48), app.dp(48)));
            final TextView n = app.text(e.said(), 13, false);
            n.setPadding(app.dp(8), 0, 0, 0);
            r.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
            r.setOnClickListener(v -> {
                if (resultsWin != null) resultsWin.dismiss();
                show(app, e);
            });
            r.setOnLongClickListener(v -> {
                e.favourite = !e.favourite;
                n.setText(e.said());
                final AvatarDb.Entry c = e.copy();
                new Thread(() -> {
                    try {
                        AvatarDb.save(c);
                    } catch (Exception ignored) {
                        // kept on the page
                    }
                }, "pulsekit-avatar-favourite").start();
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = app.dp(4);
            col.addView(r, lp);
        }
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        resultsWin = new AlertDialog.Builder(app).setTitle(title).setView(sv).setNegativeButton("Close", null).show();
    }

    /** Import: a zip (Export's) merged in, or a profile file loaded into the editor. */
    static void importFile(final MainActivity app, final java.io.File f) {
        new Thread(() -> {
            String s;
            AvatarDb.Entry profile = null;
            try {
                if (f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".zip")) {
                    java.io.InputStream in = new java.io.FileInputStream(f);
                    int n;
                    try {
                        n = AvatarDb.unzip(in);
                    } finally {
                        in.close();
                    }
                    s = n == 0 ? f.getName() + " has no Avatar editor profiles" : "Imported " + n + (n == 1 ? " profile" : " profiles") + " from " + f.getName();
                } else {
                    profile = AvatarDb.readProfile(new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8));
                    s = profile == null ? f.getName() + " is not an avatar profile" : "Loaded the profile " + profile.name;
                }
            } catch (Exception ex) {
                s = "Could not import " + f.getName() + ": " + ex.getMessage();
            }
            final String m = s;
            final AvatarDb.Entry p = profile;
            app.runOnUiThread(() -> {
                say(app, m);
                if (p != null) show(app, p);
            });
        }, "pulsekit-avatar-import").start();
    }

    /** Export: the database and its thumbnails as avatar-editor.zip (Download). */
    static void export(final MainActivity app) {
        new Thread(() -> {
            String s;
            try {
                final byte[] zip = AvatarDb.zip();
                final String[] at = {null};
                final java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
                app.runOnUiThread(() -> {
                    try {
                        at[0] = ArtJava.publish(app, "avatar-editor.zip", zip, null);
                    } catch (Exception ignored) {
                        // said below
                    }
                    done.countDown();
                });
                done.await(30, java.util.concurrent.TimeUnit.SECONDS);
                s = at[0] == null ? "Could not save avatar-editor.zip" : "Exported " + AvatarDb.all().size() + " profiles: " + at[0];
            } catch (Exception ex) {
                s = "Could not export: " + ex.getMessage();
            }
            final String m = s;
            app.runOnUiThread(() -> say(app, m));
        }, "pulsekit-avatar-export").start();
    }
}
