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
    /** The File menu shown last (the tests). */
    static android.widget.PopupMenu fileMenu;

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
        sources(app, col);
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
        // File: the Background and Action tables (SogniChat's Process backgrounds only and Process actions), in editors of their own.
        final TextView file = app.outline("File \u25be", false, null);
        file.setTag("avatar-editor-file");
        file.setOnClickListener(v -> {
            android.widget.PopupMenu menu = new android.widget.PopupMenu(app, file);
            menu.getMenu().add(0, PromptVault.BACKGROUND_PART, 0, PartTables.title(PromptVault.BACKGROUND_PART));
            menu.getMenu().add(0, PromptVault.ACTION_PART, 1, PartTables.title(PromptVault.ACTION_PART));
            menu.setOnMenuItemClickListener(item -> {
                PartTableScreen.show(app, item.getItemId());
                return true;
            });
            fileMenu = menu;
            menu.show();
        });
        for (TextView b : new TextView[] {file, search, saved, star}) {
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
        // Save as, Import and Export in a row of their own (with Save and Close in the window's bar, five did not fit a phone:
        // all but Save were off the screen).
        LinearLayout files = app.row();
        TextView saveAs = app.outline("Save as", false, v -> {
            take(entry);
            String n = entry.name.isEmpty() ? "avatar" : entry.name.replaceAll("[\\\\/:*?\"<>|]", "_");
            SaveText.save(app, n + AvatarDb.PROFILE_EXT, AvatarDb.profile(entry));
        });
        saveAs.setTag("avatar-editor-save-as");
        TextView imp = app.outline("Import", false, v -> MediaBrowser.choose(app, (n, f) -> importFile(app, f), null));
        imp.setTag("avatar-editor-import");
        TextView exp = app.outline("Export", false, v -> export(app));
        exp.setTag("avatar-editor-export");
        for (TextView b : new TextView[] {saveAs, imp, exp}) {
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
            bl.rightMargin = app.dp(6);
            files.addView(b, bl);
        }
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-2, -2);
        fl.topMargin = app.dp(8);
        col.addView(files, fl);
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        last = new AlertDialog.Builder(app).setTitle(AvatarDb.TITLE).setView(sv)
            .setPositiveButton("Save", null)
            .setNegativeButton("Close", null).create();
        last.setOnShowListener(d -> {
            android.widget.Button save = last.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setTag("avatar-editor-save");
            save.setOnClickListener(v -> save(app, entry));
        });
        last.show();
        // A scanned profile's pictures: their thumbnails made now (only thumbnails are kept).
        fillThumbs(app, entry);
    }

    /** Thumbnails of the profile's pictures that have none yet (a scanned profile's). */
    static void fillThumbs(MainActivity app, AvatarDb.Entry e) {
        for (String kind : AvatarDb.KINDS) {
            String o = e.orig.get(kind);
            if (o != null && !o.isEmpty() && AvatarDb.thumbFile(e.thumb.get(kind)) == null) attach(app, e, kind, o);
        }
        for (final String[] a : e.autosend) if (a[0] == null || a[0].isEmpty()) attachAutosend(app, a);
    }

    /** A picture somewhere (a path, or an address such as content://) as a file to read: an address copied into the cache. */
    static String localPath(MainActivity app, String where) {
        if (where == null || !where.startsWith("content://")) return where;
        try {
            java.io.File dir = new java.io.File(app.getCacheDir(), "avatar-scan");
            dir.mkdirs();
            String n = android.net.Uri.parse(where).getLastPathSegment();
            n = n == null ? "picture" : n.replaceAll("^.*[/:]", "").replaceAll("[\\\\/:*?\"<>|]", "_");
            java.io.File to = new java.io.File(dir, n);
            java.io.InputStream in = app.getContentResolver().openInputStream(android.net.Uri.parse(where));
            if (in == null) return null;
            try {
                java.nio.file.Files.copy(in, to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } finally {
                in.close();
            }
            return to.getAbsolutePath();
        } catch (Exception ex) {
            return null;
        }
    }

    static void attachAutosend(final MainActivity app, final String[] a) {
        new Thread(() -> {
            try {
                String local = localPath(app, a[1]);
                byte[] jpg = local == null ? null : Thumbs.thumb(local, 256);
                if (jpg != null) a[0] = AvatarDb.keepThumb(a[1], jpg);
            } catch (Exception ignored) {
                // no thumbnail
            }
        }, "pulsekit-avatar-thumb").start();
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
        // The Action: from the Action table (a row picked, or one at random), linked to its row.
        if (AvatarDb.tableOf(kind) >= 0) tableTools(app, col, entry, kind, t);
    }

    /** The scan's results (the tests); what Scan found last. */
    static volatile java.util.List<AvatarDb.Entry> lastScan = new java.util.ArrayList<AvatarDb.Entry>();
    static AlertDialog scanResults;
    static final String[] SOURCES = {"Input folder", "Program group", "Batch log"};
    static final String KEY = "pk-avatar-scan-";

    /** Above the sections: the source (an input folder, a program's group, a batch log entry), Scan and Results. */
    static void sources(final MainActivity app, LinearLayout col) {
        final android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        final android.widget.Spinner source = spinner(app, java.util.Arrays.asList(SOURCES), "avatar-scan-source");
        source.setSelection(Math.min(SOURCES.length - 1, prefs.getInt(KEY + "source", 0)));
        col.addView(source);
        // The folder.
        final LinearLayout folderPart = app.col();
        final String[] folder = {prefs.getString(KEY + "folder", "")};
        final TextView folderName = app.text(folder[0].isEmpty() ? "(no folder)" : MediaDir.label(folder[0]), 13, false);
        folderName.setTag("avatar-scan-folder-name");
        final CheckBox deep = new CheckBox(app);
        deep.setText("Include subfolders");
        deep.setTag("avatar-scan-subfolders");
        deep.setChecked(prefs.getBoolean(KEY + "deep", false));
        TextView browse = app.outline("Browse", false, v -> MediaBrowser.chooseFolder(app, got -> {
            folder[0] = got == null ? "" : got;
            folderName.setText(folder[0].isEmpty() ? "(no folder)" : MediaDir.label(folder[0]));
            prefs.edit().putString(KEY + "folder", folder[0]).apply();
        }, null));
        browse.setTag("avatar-scan-browse");
        LinearLayout frow = app.row();
        frow.addView(browse);
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(0, -2, 1f);
        fl.leftMargin = app.dp(8);
        frow.addView(folderName, fl);
        folderPart.addView(frow);
        folderPart.addView(deep);
        col.addView(folderPart);
        // The group: a program and one of its groups.
        final LinearLayout groupPart = app.col();
        final java.util.List<String> apps = new java.util.ArrayList<String>();
        try {
            apps.addAll(PromptVault.open(app.getFilesDir()).sogniSectionApps());
        } catch (Exception ignored) {
            // none
        }
        if (!apps.contains("SogniPadd")) apps.add(0, "SogniPadd");
        final android.widget.Spinner fromApp = spinner(app, apps, "avatar-scan-program");
        final android.widget.Spinner fromGroup = spinner(app, new java.util.ArrayList<String>(), "avatar-scan-group");
        final Runnable groupsOf = () -> {
            java.util.List<String> gs = new java.util.ArrayList<String>();
            try {
                gs.addAll(SogniSections.groupNames(PromptVault.open(app.getFilesDir()).sogniSections(apps.get(Math.max(0, fromApp.getSelectedItemPosition())))));
            } catch (Exception ignored) {
                // none
            }
            fill(app, fromGroup, gs);
        };
        fromApp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, android.view.View v, int i, long id) {
                groupsOf.run();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) {
            }
        });
        groupsOf.run();
        groupPart.addView(fromApp);
        groupPart.addView(fromGroup);
        col.addView(groupPart);
        // The batch log: its entries, newest first.
        final LinearLayout logPart = app.col();
        final java.util.List<Logs.Entry> logs = new java.util.ArrayList<Logs.Entry>();
        try {
            for (Logs.Entry e : Logs.entries(BatchLog.TYPE)) {
                logs.add(e);
                if (logs.size() >= 60) break;
            }
        } catch (Exception ignored) {
            // none
        }
        java.util.List<String> titles = new java.util.ArrayList<String>();
        for (Logs.Entry e : logs) titles.add(e.title);
        if (titles.isEmpty()) titles.add("(no batch logs)");
        final android.widget.Spinner fromLog = spinner(app, titles, "avatar-scan-log");
        logPart.addView(fromLog);
        col.addView(logPart);
        final Runnable showPart = () -> {
            int s = source.getSelectedItemPosition();
            folderPart.setVisibility(s == 0 ? 0 : 8);
            groupPart.setVisibility(s == 1 ? 0 : 8);
            logPart.setVisibility(s == 2 ? 0 : 8);
        };
        source.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, android.view.View v, int i, long id) {
                prefs.edit().putInt(KEY + "source", i).apply();
                showPart.run();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) {
            }
        });
        showPart.run();
        // Scan and Results.
        LinearLayout row = app.row();
        final TextView status = app.text(lastScan.isEmpty() ? "" : "Last scan: " + lastScan.size() + " found", 12, false);
        status.setTag("avatar-scan-status");
        final TextView results = app.outline("Results", false, v -> scanResults(app, lastScan));
        results.setTag("avatar-scan-results");
        results.setAlpha(lastScan.isEmpty() ? 0.4f : 1f);
        TextView scan = app.outline("Scan", false, v -> {
            int s = source.getSelectedItemPosition();
            prefs.edit().putBoolean(KEY + "deep", deep.isChecked()).apply();
            String what;
            if (s == 0) {
                if (folder[0].isEmpty()) {
                    say(app, "Browse for a folder first");
                    return;
                }
                what = MediaDir.label(folder[0]);
            } else if (s == 1) {
                if (fromGroup.getSelectedItem() == null) {
                    say(app, "The program has no groups");
                    return;
                }
                what = apps.get(Math.max(0, fromApp.getSelectedItemPosition())) + "'s group " + fromGroup.getSelectedItem();
            } else {
                if (logs.isEmpty()) {
                    say(app, "No batch logs yet");
                    return;
                }
                what = logs.get(Math.max(0, fromLog.getSelectedItemPosition())).title;
            }
            status.setText("Scanning " + what + "\u2026");
            final String app0 = s == 1 ? apps.get(Math.max(0, fromApp.getSelectedItemPosition())) : null;
            final String group0 = s == 1 ? String.valueOf(fromGroup.getSelectedItem()) : null;
            final Logs.Entry log0 = s == 2 ? logs.get(Math.max(0, fromLog.getSelectedItemPosition())) : null;
            final String folder0 = folder[0];
            final boolean deep0 = deep.isChecked();
            final String what0 = what;
            new Thread(() -> {
                java.util.List<AvatarDb.Entry> got;
                try {
                    if (app0 != null) {
                        java.util.List<PromptVault.SogniSection> in = new java.util.ArrayList<PromptVault.SogniSection>();
                        for (PromptVault.SogniSection x : PromptVault.open(app.getFilesDir()).sogniSections(app0)) if (SectionCollection.same(group0, x.group)) in.add(x);
                        got = AvatarScan.fromSections(in);
                    } else if (log0 != null) got = AvatarScan.fromFiles(BatchLog.files(Logs.text(log0)), w -> read(app, w));
                    else got = AvatarScan.fromFiles(folderFiles(app, folder0, deep0), w -> read(app, w));
                } catch (Exception ex) {
                    got = new java.util.ArrayList<AvatarDb.Entry>();
                }
                final java.util.List<AvatarDb.Entry> found = got;
                app.runOnUiThread(() -> {
                    lastScan = found;
                    status.setText("Scanned " + what0 + ": " + found.size() + (found.size() == 1 ? " profile" : " profiles"));
                    results.setAlpha(found.isEmpty() ? 0.4f : 1f);
                    say(app, status.getText().toString());
                });
            }, "pulsekit-avatar-scan").start();
        });
        scan.setTag("avatar-scan");
        row.addView(scan);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
        rl.leftMargin = app.dp(8);
        row.addView(results, rl);
        col.addView(row);
        col.addView(status);
    }

    static android.widget.Spinner spinner(MainActivity app, java.util.List<String> items, String tag) {
        android.widget.Spinner s = new android.widget.Spinner(app);
        s.setTag(tag);
        fill(app, s, items);
        return s;
    }

    static void fill(MainActivity app, android.widget.Spinner s, java.util.List<String> items) {
        android.widget.ArrayAdapter<String> a = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
    }

    /** A text where it is (a path or an address). */
    static String read(MainActivity app, String where) throws Exception {
        if (where == null) return null;
        if (!where.startsWith("content://")) {
            java.io.File f = new java.io.File(where);
            return f.isFile() ? new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8") : null;
        }
        java.io.InputStream in = app.getContentResolver().openInputStream(android.net.Uri.parse(where));
        if (in == null) return null;
        try {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int r; (r = in.read(b)) > 0; ) o.write(b, 0, r);
            return new String(o.toByteArray(), "UTF-8");
        } finally {
            in.close();
        }
    }

    /** A folder's texts and pictures: name (under it) → where. */
    static java.util.Map<String, String> folderFiles(MainActivity app, String folder, boolean deep) {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<String, String>();
        if (folder.startsWith("content://")) {
            android.net.Uri tree = android.net.Uri.parse(folder);
            java.util.List<String[]> kids = new java.util.ArrayList<String[]>();
            MidiFolder.listKids(app, n -> n.toLowerCase(java.util.Locale.ROOT).endsWith(".txt") || AvatarScan.picture(n), tree, MidiFolder.startDoc(tree), "", deep, kids, 0);
            for (String[] k : kids) out.put(k[1], android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, k[0]).toString());
        } else walk(new java.io.File(folder), "", deep, out);
        return out;
    }

    static void walk(java.io.File dir, String under, boolean deep, java.util.Map<String, String> out) {
        java.io.File[] fs = dir.listFiles();
        if (fs == null) return;
        java.util.Arrays.sort(fs);
        for (java.io.File f : fs) {
            if (f.isDirectory()) {
                if (deep) walk(f, under + f.getName() + "/", true, out);
            } else if (f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".txt") || AvatarScan.picture(f.getName())) out.put(under + f.getName(), f.getAbsolutePath());
        }
    }

    /** A batch log entry's (or other) files opened in the editor: one profile straight in, several listed in Results. */
    static void openFiles(final MainActivity app, final java.util.Map<String, String> files, final String title) {
        init(app);
        app.setNow("Avatar editor: reading " + title + "\u2026");
        new Thread(() -> {
            final java.util.List<AvatarDb.Entry> got = AvatarScan.fromFiles(files, w -> read(app, w));
            app.runOnUiThread(() -> {
                lastScan = got;
                if (got.isEmpty()) say(app, "No avatar or action texts in " + title);
                else if (got.size() == 1) show(app, got.get(0));
                else scanResults(app, got);
            });
        }, "pulsekit-avatar-open").start();
    }

    static final String[] RESULT_TYPES = {"all", "avatar", "action", "random_avatar"};
    static final String RESULTS_TITLE = "Pick a file to open";
    static final String RESULTS_HOW = "Tap a file to open it in the Avatar editor (long press: a favourite). The list can be narrowed by type or by words in its name or text.";

    /** Results: the profiles found, a type to show (All, avatar, action, random avatar) and a search; a tap loads one, a long press makes it a favourite (saved). */
    static void scanResults(final MainActivity app, final java.util.List<AvatarDb.Entry> all) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(12), app.dp(6), app.dp(12), app.dp(6));
        // (Not a search window: what a tap does, first.)
        TextView how = app.text(RESULTS_HOW, 13, false);
        how.setTag("avatar-results-how");
        col.addView(how);
        LinearLayout bar = app.row();
        final android.widget.Spinner type = spinner(app, java.util.Arrays.asList(RESULT_TYPES), "avatar-results-type");
        bar.addView(type, new LinearLayout.LayoutParams(0, -2, 1f));
        final EditText term = new EditText(app);
        term.setHint("Filter by name or text");
        term.setSingleLine(true);
        term.setTag("avatar-results-term");
        bar.addView(term, new LinearLayout.LayoutParams(0, -2, 1.2f));
        final LinearLayout list = app.col();
        TextView go = app.outline("\uD83D\uDD0D", false, null);
        go.setTag("avatar-results-search");
        bar.addView(go);
        col.addView(bar);
        col.addView(list);
        final Runnable fill = () -> rows(app, list, AvatarScan.filter(all, RESULT_TYPES[Math.max(0, type.getSelectedItemPosition())], term.getText().toString()));
        go.setOnClickListener(v -> fill.run());
        type.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, android.view.View v, int i, long id) {
                fill.run();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) {
            }
        });
        fill.run();
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        scanResults = new AlertDialog.Builder(app).setTitle(RESULTS_TITLE + " \u00b7 " + all.size()).setView(sv).setNegativeButton("Close", null).show();
    }

    /** The results' rows: a thumbnail (made off the screen's thread from the original), the name and the first line. */
    static void rows(final MainActivity app, LinearLayout list, java.util.List<AvatarDb.Entry> shownList) {
        list.removeAllViews();
        if (shownList.isEmpty()) list.addView(app.text("None.", 13, false));
        for (int i = 0; i < shownList.size() && i < 300; i++) {
            final AvatarDb.Entry e = shownList.get(i);
            LinearLayout r = app.row();
            r.setTag("avatar-scan-result:" + i);
            final ImageView iv = new ImageView(app);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(0xFF2A2A2A);
            final String o = e.orig.containsKey("avatar") ? e.orig.get("avatar") : e.orig.get("action");
            if (o != null && i < 60) new Thread(() -> {
                String local = localPath(app, o);
                byte[] jpg = local == null ? null : Thumbs.thumb(local, 96);
                if (jpg == null) return;
                final android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(jpg, 0, jpg.length);
                app.runOnUiThread(() -> iv.setImageBitmap(bm));
            }, "pulsekit-avatar-result-thumb").start();
            r.addView(iv, new LinearLayout.LayoutParams(app.dp(48), app.dp(48)));
            final TextView n = app.text(e.said() + " (" + e.type + ")", 13, false);
            n.setPadding(app.dp(8), 0, 0, 0);
            r.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
            r.setOnClickListener(v -> {
                if (scanResults != null) scanResults.dismiss();
                show(app, e);
            });
            r.setOnLongClickListener(v -> {
                favourite(app, e, n);
                return true;
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = app.dp(4);
            list.addView(r, lp);
        }
    }

    /** A result's long press: a favourite (saved in the database with its thumbnails), or not any more. */
    static void favourite(final MainActivity app, final AvatarDb.Entry e, final TextView n) {
        e.favourite = !e.favourite;
        n.setText(e.said() + " (" + e.type + ")");
        final AvatarDb.Entry c = e.copy();
        new Thread(() -> {
            String s;
            try {
                for (String kind : AvatarDb.KINDS) {
                    String o = c.orig.get(kind);
                    if (o == null || AvatarDb.thumbFile(c.thumb.get(kind)) != null) continue;
                    String local = localPath(app, o);
                    byte[] jpg = local == null ? null : Thumbs.thumb(local, 256);
                    if (jpg != null) c.thumb.put(kind, AvatarDb.keepThumb(o, jpg));
                }
                AvatarDb.Entry kept = AvatarDb.save(c);
                e.id = kept.id;
                e.thumb.putAll(kept.thumb);
                s = (c.favourite ? "A favourite now: " : "Not a favourite now: ") + (c.name.isEmpty() ? "the profile" : c.name);
            } catch (Exception ex) {
                s = "Could not save: " + ex.getMessage();
            }
            final String m = s;
            app.runOnUiThread(() -> say(app, m));
        }, "pulsekit-avatar-favourite").start();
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
            String local = localPath(app, path);
            byte[] jpg = local == null ? null : Thumbs.thumb(local, 256);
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
        if (o != null && (o.startsWith("content://") || new java.io.File(o).isFile())) {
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
            e.link.remove("background");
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

    /** Each kind's link line ("Linked: Action table row 12 (Testi_5.txt)"). */
    static final java.util.Map<String, TextView> LINKS = new java.util.HashMap<String, TextView>();
    /** Tests: the row From table… takes (its id) instead of asking. */
    static volatile Long pickRow;
    /** The last From table… list shown (tests). */
    static AlertDialog tableWin;

    /** From <table> table…, Random <kind>, and the link line: the kind's text from the Background or Action table. */
    static void tableTools(final MainActivity app, LinearLayout col, final AvatarDb.Entry entry, final String kind, final EditText t) {
        final int table = AvatarDb.tableOf(kind);
        final String word = PartTables.word(table);
        LinearLayout r = app.row();
        TextView from = app.outline("From " + word + " table\u2026", false, v -> rows(app, table, rows -> pickFrom(app, entry, kind, t, rows)));
        from.setTag("avatar-editor-from-table:" + kind);
        TextView rnd = app.outline("Random " + word.toLowerCase(java.util.Locale.ROOT), false, v -> rows(app, table, rows -> {
            if (rows.isEmpty()) say(app, AvatarDb.emptyTable(kind));
            else use(app, entry, kind, t, AvatarDb.random(rows, new java.util.Random()), rows);
        }));
        rnd.setTag("avatar-editor-random-table:" + kind);
        r.addView(from);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = app.dp(6);
        r.addView(rnd, lp);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-2, -2);
        rp.topMargin = app.dp(6);
        col.addView(r, rp);
        final TextView linked = app.text("", 12, false);
        linked.setTag("avatar-editor-link:" + kind);
        LINKS.put(kind, linked);
        col.addView(linked);
        rows(app, table, rows -> linked.setText(AvatarDb.linkSaid(entry, kind, rows)));
    }

    /** The table's rows, read off the screen's thread, then `then` on it. */
    static void rows(final MainActivity app, final int table, final java.util.function.Consumer<java.util.List<pulsekit.PromptVault.PartRow>> then) {
        new Thread(() -> {
            java.util.List<pulsekit.PromptVault.PartRow> got;
            try {
                got = pulsekit.PromptVault.open(app.getFilesDir()).parts(table);
            } catch (Exception ex) {
                got = new java.util.ArrayList<pulsekit.PromptVault.PartRow>();
            }
            final java.util.List<pulsekit.PromptVault.PartRow> rows = got;
            app.runOnUiThread(() -> then.accept(rows));
        }, "pulsekit-avatar-table").start();
    }

    /** The row's text into the kind's field, the entry linked to it. */
    static void use(MainActivity app, AvatarDb.Entry entry, String kind, EditText t, pulsekit.PromptVault.PartRow row, java.util.List<pulsekit.PromptVault.PartRow> rows) {
        if (row == null) return;
        AvatarDb.take(entry, kind, row);
        t.setText(entry.get(kind));
        TextView l = LINKS.get(kind);
        if (l != null) l.setText(AvatarDb.linkSaid(entry, kind, rows));
    }

    /** From <table> table…: a search and the rows (a tap takes one). */
    static void pickFrom(final MainActivity app, final AvatarDb.Entry entry, final String kind, final EditText t, final java.util.List<pulsekit.PromptVault.PartRow> rows) {
        if (rows.isEmpty()) {
            say(app, AvatarDb.emptyTable(kind));
            return;
        }
        if (pickRow != null) {
            for (pulsekit.PromptVault.PartRow r : rows) if (r.id == pickRow) use(app, entry, kind, t, r, rows);
            return;
        }
        LinearLayout box = app.col();
        box.setPadding(app.dp(12), app.dp(6), app.dp(12), 0);
        final EditText search = new EditText(app);
        search.setTag("avatar-editor-table-search");
        search.setHint("Search (* and ? as wildcards)");
        search.setSingleLine(true);
        box.addView(search, new LinearLayout.LayoutParams(-1, -2));
        final TextView count = app.text("", 12, false);
        box.addView(count);
        final android.widget.ListView list = new android.widget.ListView(app);
        list.setTag("avatar-editor-table-list");
        box.addView(list, new LinearLayout.LayoutParams(-1, app.dp(360)));
        final java.util.List<pulsekit.PromptVault.PartRow> shown = new java.util.ArrayList<pulsekit.PromptVault.PartRow>();
        final android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_list_item_1, new java.util.ArrayList<String>());
        list.setAdapter(ad);
        final Runnable fill = () -> {
            java.util.List<pulsekit.PromptVault.PartRow> found = PartTables.search(rows, search.getText().toString());
            shown.clear();
            ad.clear();
            for (int i = 0; i < found.size() && i < PartTables.SHOWN; i++) {
                shown.add(found.get(i));
                ad.add(PartTables.said(found.get(i)));
            }
            ad.notifyDataSetChanged();
            count.setText(found.size() + " of " + rows.size() + (found.size() > PartTables.SHOWN ? " (the first " + PartTables.SHOWN + " shown: search to narrow)" : ""));
        };
        fill.run();
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}

            public void onTextChanged(CharSequence c, int a, int b, int d) {}

            public void afterTextChanged(android.text.Editable e) {
                fill.run();
            }
        });
        tableWin = new AlertDialog.Builder(app).setTitle(PartTables.word(AvatarDb.tableOf(kind)) + " table").setView(box).setNegativeButton("Cancel", null).show();
        list.setOnItemClickListener((p, v, pos, id) -> {
            use(app, entry, kind, t, shown.get(pos), rows);
            tableWin.dismiss();
        });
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
        // The background: from the Background table (a row picked, or one at random), linked to its row.
        tableTools(app, col, e, kind, t);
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
