package pulsekit;

import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** File > Word lists: the lists (a tap opens one), New list; each list's name and words (one per line), Save, Save as, Delete. */
final class WordListsScreen {
    private WordListsScreen() {
    }

    /** The list window and the editor shown last (the tests). */
    static AlertDialog last, editor;
    /** What Export or Import said last (the tests). */
    static volatile String listsSaid;

    /** The tab shown (0 Avatar, 1 Action, 2 Background): kept while Pulsekit runs. */
    static int tab;
    static final String[] TAB_ABOUT = {
        "Words a text is looked through for, one per line. SogniChat's Group by word list (its Batch tab) puts each avatar text with one of them into the group named after the word.",
        "Words of what she does (poses, acts). Action Collections' Rescan all sorts the Action table into the groups of these lists.",
        "Words of places, things and light. Background Collections' Rescan all sorts the Background table into the groups of these lists."};

    static void show(final MainActivity app, int which) {
        tab = which;
        show(app);
    }

    static void show(final MainActivity app) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        // Tabs: Avatar (avatar and whole-answer lists), Action, Background; each with its own lists, New list, Export and Import.
        LinearLayout tabs = app.row();
        for (int i = 0; i < WordLists.TABS.length; i++) {
            final int t = i;
            TextView tb = app.outline(WordLists.TABS[i] + " (" + WordLists.namesIn(i).size() + ")", i == tab, v -> {
                if (t == tab) return;
                if (last != null) last.dismiss();
                show(app, t);
            });
            tb.setTag("wordlists-tab:" + WordLists.TABS[i]);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
            tl.rightMargin = app.dp(6);
            tabs.addView(tb, tl);
        }
        col.addView(tabs);
        TextView about = app.text(TAB_ABOUT[tab], 12, false);
        col.addView(about);
        java.util.List<String> names = WordLists.namesIn(tab);
        if (names.isEmpty()) col.addView(app.text("No word lists under " + WordLists.TABS[tab] + " yet: New list makes one, Import brings a zip's.", 14, false));
        for (final String n : names) {
            TextView b = app.outline(n + "  (" + WordLists.count(n) + ") \u00b7 " + WordLists.category(n), false, v -> {
                if (last != null) last.dismiss();
                edit(app, n);
            });
            b.setTag("wordlist:" + n);
            // Delete after each list (asked first): the list's file goes; its groups and their sections stay.
            TextView del = app.outline("Delete", false, v -> askDelete(app, n));
            del.setTag("wordlist-del:" + n);
            LinearLayout row = new LinearLayout(app);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.addView(b, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
            dlp.leftMargin = app.dp(8);
            row.addView(del, dlp);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.topMargin = app.dp(6);
            col.addView(row, lp);
        }
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        // Export (all the lists in a zip, Download) and Import (such a zip: the lists of the same name replaced): bottom left.
        last = new AlertDialog.Builder(app).setTitle(WordLists.TITLE + " \u00b7 " + WordLists.TABS[tab]).setView(sv)
            .setPositiveButton("New list", (d, w) -> edit(app, null))
            .setNeutralButton("Export", null)
            .setNegativeButton("Close", null).create();
        last.setOnShowListener(d -> {
            android.widget.Button export = last.getButton(AlertDialog.BUTTON_NEUTRAL);
            export.setTag("wordlists-export");
            export.setOnClickListener(v -> {
                try {
                    String zn = "word-lists-" + WordLists.TABS[tab].toLowerCase(java.util.Locale.ROOT) + ".zip";
                    String at = ArtJava.publish(app, zn, WordLists.zipOf(WordLists.namesIn(tab)), null);
                    listsSaid = at == null ? "Could not save " + zn : WordLists.namesIn(tab).size() + " " + WordLists.TABS[tab] + " word lists exported: " + at;
                } catch (Exception ex) {
                    listsSaid = "Could not export: " + ex.getMessage();
                }
                app.setNow(listsSaid);
                android.widget.Toast.makeText(app, listsSaid, 1).show();
            });
            if (export.getParent() instanceof android.view.ViewGroup) {
                android.widget.Button imp = new android.widget.Button(app, null, android.R.attr.buttonBarButtonStyle);
                imp.setText("Import");
                imp.setTag("wordlists-import");
                imp.setOnClickListener(v -> MediaBrowser.choose(app, (n, f) -> {
                    try (java.io.InputStream in = new java.io.FileInputStream(f)) {
                        // (Into this tab: the lists' main category the tab's.)
                        java.util.List<String> got = WordLists.unzipInto(in, tab);
                        listsSaid = got.size() + " word lists imported under " + WordLists.TABS[tab] + ": " + String.join(", ", got);
                    } catch (Exception ex) {
                        listsSaid = "Could not import " + n + ": " + ex.getMessage();
                    }
                    app.setNow(listsSaid);
                    android.widget.Toast.makeText(app, listsSaid, 1).show();
                    if (last != null) last.dismiss();
                    show(app);
                }, null));
                android.view.ViewGroup bar = (android.view.ViewGroup) export.getParent();
                bar.addView(imp, bar.indexOfChild(export) + 1);
            }
        });
        last.show();
    }

    /** The list's Delete question (the tests). */
    static AlertDialog deleteAsk;

    /** Delete `name`? Yes: its file deleted and the lists shown again. */
    static void askDelete(final MainActivity app, final String name) {
        deleteAsk = new AlertDialog.Builder(app).setTitle("Delete " + name + "?")
            .setMessage("The word list " + name + " (" + WordLists.words(name).size() + " words) is deleted. The groups it made and their sections stay.")
            .setPositiveButton("Delete", (d, w) -> {
                boolean ok = WordLists.delete(name);
                listsSaid = ok ? "Word list " + name + " deleted" : "Word list " + name + " could not be deleted";
                app.setNow(listsSaid);
                if (last != null) last.dismiss();
                show(app);
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** Synonyms' window and its name question, Folder import's window and what it said (the tests). */
    static AlertDialog synonymsAsk, synonymsName, importer;
    static volatile String importSaid;

    /** Synonyms: the list's words (not in a synonyms line yet) ticked; Add to Synonyms list asks the group's name, and the words go under it. */
    static void synonyms(final MainActivity app, final EditText words) {
        final java.util.List<String> plain = new java.util.ArrayList<String>();
        for (String l : words.getText().toString().split("\n")) if (!l.trim().isEmpty() && l.indexOf('=') < 0) plain.add(l.trim());
        if (plain.isEmpty()) {
            android.widget.Toast.makeText(app, "No words to group: add words first", 0).show();
            return;
        }
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        col.addView(app.text("Tick the words that mean the same; they then make one group (redhead, red-head, red-haired: Red hair).", 12, false));
        final java.util.List<android.widget.CheckBox> boxes = new java.util.ArrayList<android.widget.CheckBox>();
        for (String w : plain) {
            android.widget.CheckBox b = new android.widget.CheckBox(app);
            b.setText(w);
            b.setTag("synonym:" + w);
            boxes.add(b);
            col.addView(b);
        }
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        synonymsAsk = new AlertDialog.Builder(app).setTitle("Synonyms").setView(sv)
            .setPositiveButton("Add to Synonyms list", (d, w) -> {
                final java.util.List<String> picked = new java.util.ArrayList<String>();
                for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isChecked()) picked.add(plain.get(i));
                if (picked.isEmpty()) {
                    android.widget.Toast.makeText(app, "No word ticked", 0).show();
                    return;
                }
                final EditText name = new EditText(app);
                name.setSingleLine(true);
                name.setHint("The group's name, e.g. Red hair");
                name.setTag("synonyms-name");
                name.setText(picked.get(0));
                synonymsName = new AlertDialog.Builder(app).setTitle("Synonyms list's name").setView(name)
                    .setPositiveButton("OK", (d2, w2) -> addSynonyms(words, name.getText().toString().trim(), picked))
                    .setNegativeButton("Cancel", null).show();
            })
            .setNegativeButton("Cancel", null).show();
    }

    /** The ticked words out of their own lines, one synonyms line in their place (Save keeps it). */
    static void addSynonyms(EditText words, String name, java.util.List<String> picked) {
        if (name.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        boolean placed = false;
        for (String l : words.getText().toString().split("\n")) {
            String t = l.trim();
            if (picked.contains(t)) {
                if (!placed) sb.append(WordLists.synonymsLine(name, picked)).append('\n');
                placed = true;
                continue;
            }
            if (!t.isEmpty()) sb.append(t).append('\n');
        }
        if (!placed) sb.append(WordLists.synonymsLine(name, picked)).append('\n');
        words.setText(sb.toString());
    }

    static final String IMPORT_KEY = "pk-wordscan-";

    /**
     * Folder import: the texts of a folder (Include subfolders) or of a program's group scanned; each avatar section with a
     * word of the list into the program's group of that word. Skip already processed and Reset; Files and unprocessed counted;
     * the output (files, words matched, group operations) shown, and kept as a log (File > Logs, Words and groups).
     */
    static void folderImport(final MainActivity app, final String list) {
        final android.content.SharedPreferences prefs = app.getSharedPreferences(MainActivity.UI_PREFS, 0);
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        // Source: a folder or a program's group.
        final android.widget.RadioGroup source = new android.widget.RadioGroup(app);
        source.setOrientation(LinearLayout.HORIZONTAL);
        final android.widget.RadioButton fromFolder = new android.widget.RadioButton(app);
        fromFolder.setText("Input folder");
        fromFolder.setId(android.view.View.generateViewId());
        fromFolder.setTag("import-from-folder");
        final android.widget.RadioButton fromGroup = new android.widget.RadioButton(app);
        fromGroup.setText("A program's group");
        fromGroup.setId(android.view.View.generateViewId());
        fromGroup.setTag("import-from-group");
        source.addView(fromFolder);
        source.addView(fromGroup);
        col.addView(source);
        // The folder: Browse, Include subfolders, Skip already processed, Reset; Files and unprocessed.
        final LinearLayout folderPart = app.col();
        final String[] folder = {prefs.getString(IMPORT_KEY + "folder", "")};
        final TextView folderName = app.text(folder[0].isEmpty() ? "(no folder)" : MediaDir.label(folder[0]), 13, false);
        folderName.setTag("import-folder-name");
        final TextView counts = app.text("", 12, false);
        counts.setTag("import-counts");
        final android.widget.CheckBox deep = new android.widget.CheckBox(app);
        deep.setText("Include subfolders");
        deep.setTag("import-subfolders");
        deep.setChecked(prefs.getBoolean(IMPORT_KEY + "deep", false));
        final android.widget.CheckBox skip = new android.widget.CheckBox(app);
        skip.setText("Skip already processed");
        skip.setTag("import-skip");
        skip.setChecked(prefs.getBoolean(IMPORT_KEY + "skip", true));
        final Runnable recount = () -> countTexts(app, folder[0], deep.isChecked(), counts);
        LinearLayout frow = app.row();
        TextView browse = app.outline("Browse", false, v -> MediaBrowser.chooseFolder(app, got -> {
            folder[0] = got == null ? "" : got;
            folderName.setText(folder[0].isEmpty() ? "(no folder)" : MediaDir.label(folder[0]));
            prefs.edit().putString(IMPORT_KEY + "folder", folder[0]).apply();
            recount.run();
        }, null));
        browse.setTag("import-browse");
        TextView reset = app.outline("Reset", false, v -> {
            if (folder[0].isEmpty()) return;
            int gone = ChatFolder.clearDone(scanKey(folder[0]));
            importSaid = "Reset: " + gone + (gone == 1 ? " file" : " files") + " unprocessed again";
            android.widget.Toast.makeText(app, importSaid, 0).show();
            recount.run();
        });
        reset.setTag("import-reset");
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-2, -2);
        flp.rightMargin = app.dp(6);
        frow.addView(browse, flp);
        frow.addView(reset, flp);
        folderPart.addView(frow);
        folderPart.addView(folderName);
        folderPart.addView(counts);
        folderPart.addView(deep);
        folderPart.addView(skip);
        deep.setOnCheckedChangeListener((b, on) -> {
            prefs.edit().putBoolean(IMPORT_KEY + "deep", on).apply();
            recount.run();
        });
        skip.setOnCheckedChangeListener((b, on) -> prefs.edit().putBoolean(IMPORT_KEY + "skip", on).apply());
        col.addView(folderPart);
        // The group: a program and one of its groups (SogniPadd's Chat nassut).
        final LinearLayout groupPart = app.col();
        final java.util.List<String> apps = new java.util.ArrayList<String>();
        // (The database read off the screen's thread, waited for a moment: a scan going on holds it, and the screen
        // waiting for it made Android close Pulsekit. Not read in time: the programs seen last.)
        final PromptVault vault = within(VAULT_WAIT, () -> PromptVault.open(app.getFilesDir()));
        java.util.List<String> appsNow = vault == null ? null : within(VAULT_WAIT, vault::sogniSectionApps);
        if (appsNow != null) APPS_SEEN = new java.util.ArrayList<String>(appsNow);
        if (APPS_SEEN != null) apps.addAll(APPS_SEEN);
        if (!apps.contains("SogniPadd")) apps.add(0, "SogniPadd");
        final android.widget.Spinner fromApp = spinner(app, apps, "import-group-program");
        final android.widget.Spinner fromName = spinner(app, new java.util.ArrayList<String>(), "import-group-name");
        // The program's groups: those seen last at once, then read off the screen's thread and shown when read.
        final java.util.function.Consumer<java.util.List<String>> showGroups = gs -> {
            android.widget.ArrayAdapter<String> a = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, gs);
            a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            fromName.setAdapter(a);
            // The group picked last (for this program), picked again.
            int at = gs.indexOf(prefs.getString(IMPORT_KEY + "groupName", ""));
            if (at >= 0) fromName.setSelection(at);
        };
        final Runnable groupsOf = () -> {
            final String of = apps.get(Math.max(0, fromApp.getSelectedItemPosition()));
            java.util.List<String> seen = GROUPS_SEEN.get(of);
            showGroups.accept(seen != null ? new java.util.ArrayList<String>(seen) : new java.util.ArrayList<String>());
            Thread t = new Thread(() -> {
                java.util.List<String> gs;
                try {
                    PromptVault v = vault != null ? vault : PromptVault.open(app.getFilesDir());
                    gs = SogniSections.groupNames(v.sogniSections(of));
                } catch (Exception ex) {
                    return;
                }
                final java.util.List<String> read = new java.util.ArrayList<String>(gs);
                GROUPS_SEEN.put(of, read);
                app.runOnUiThread(() -> {
                    if (of.equals(apps.get(Math.max(0, fromApp.getSelectedItemPosition()))) && !read.equals(seen)) showGroups.accept(new java.util.ArrayList<String>(read));
                });
            }, "pulsekit-importgroups");
            t.setDaemon(true);
            GROUP_THREADS.add(t);
            t.start();
        };
        // The program, group and target picked last: picked again when the window opens (each kept as it is picked).
        int appAt = apps.indexOf(prefs.getString(IMPORT_KEY + "app", ""));
        if (appAt >= 0) fromApp.setSelection(appAt);
        fromApp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, android.view.View v, int i, long id) {
                prefs.edit().putString(IMPORT_KEY + "app", apps.get(i)).apply();
                groupsOf.run();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) {
            }
        });
        groupsOf.run();
        groupPart.addView(app.text("Program", 12, false));
        groupPart.addView(fromApp);
        groupPart.addView(app.text("Group", 12, false));
        groupPart.addView(fromName);
        col.addView(groupPart);
        // Where the matches go: the program whose groups get them.
        col.addView(app.text("Add into the groups of", 12, false));
        final android.widget.Spinner toApp = spinner(app, apps, "import-target");
        int toAt = apps.indexOf(prefs.getString(IMPORT_KEY + "target", ""));
        if (toAt >= 0) toApp.setSelection(toAt);
        toApp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, android.view.View v, int i, long id) {
                prefs.edit().putString(IMPORT_KEY + "target", apps.get(i)).apply();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) {
            }
        });
        fromName.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, android.view.View v, int i, long id) {
                Object g = fromName.getSelectedItem();
                if (g != null) prefs.edit().putString(IMPORT_KEY + "groupName", String.valueOf(g)).apply();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) {
            }
        });
        col.addView(toApp);
        final TextView output = app.text("", 12, false);
        output.setTag("import-output");
        output.setTextIsSelectable(true);
        col.addView(output);
        source.setOnCheckedChangeListener((g, id) -> {
            boolean f = id == fromFolder.getId();
            folderPart.setVisibility(f ? android.view.View.VISIBLE : android.view.View.GONE);
            groupPart.setVisibility(f ? android.view.View.GONE : android.view.View.VISIBLE);
        });
        source.check(prefs.getBoolean(IMPORT_KEY + "group", false) ? fromGroup.getId() : fromFolder.getId());
        // The source too, kept as it is picked.
        source.setOnCheckedChangeListener((g, id) -> {
            boolean f = id == fromFolder.getId();
            folderPart.setVisibility(f ? android.view.View.VISIBLE : android.view.View.GONE);
            groupPart.setVisibility(f ? android.view.View.GONE : android.view.View.VISIBLE);
            prefs.edit().putBoolean(IMPORT_KEY + "group", !f).apply();
        });
        recount.run();
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        importer = new AlertDialog.Builder(app).setTitle("Folder import \u00b7 " + list).setView(sv)
            .setPositiveButton("Scan", null)
            .setNeutralButton("Save as", null)
            .setNegativeButton("Close", null).create();
        importer.setOnShowListener(d -> {
        // Save as: the scan's results (the output as shown) as a .txt file, its place picked.
        importer.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            String said = output.getText() == null ? "" : output.getText().toString();
            if (said.trim().isEmpty() || !said.startsWith("Files processed")) {
                android.widget.Toast.makeText(app, "Nothing to save yet: Scan first", 0).show();
                return;
            }
            SaveText.save(app, resultsName(list), said);
        });
        importer.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            boolean byGroup = fromGroup.isChecked();
            prefs.edit().putBoolean(IMPORT_KEY + "deep", deep.isChecked()).putBoolean(IMPORT_KEY + "skip", skip.isChecked()).putBoolean(IMPORT_KEY + "group", byGroup).apply();
            String target = apps.get(Math.max(0, toApp.getSelectedItemPosition()));
            if (byGroup) {
                Object g = fromName.getSelectedItem();
                if (g == null) {
                    output.setText("No group chosen");
                    return;
                }
                scanGroup(app, list, apps.get(Math.max(0, fromApp.getSelectedItemPosition())), String.valueOf(g), target, output);
            } else {
                if (folder[0].isEmpty()) {
                    output.setText("No folder chosen: Browse first");
                    return;
                }
                scanFolder(app, list, folder[0], deep.isChecked(), skip.isChecked(), target, output, recount);
            }
        });
        });
        importer.show();
    }

    /** How long the window waits for the database (a scan going on holds it). */
    static final long VAULT_WAIT = 300;
    /** The programs and their groups as read last (shown at once; read again off the screen's thread). */
    static volatile java.util.List<String> APPS_SEEN;
    static final java.util.Map<String, java.util.List<String>> GROUPS_SEEN = new java.util.concurrent.ConcurrentHashMap<String, java.util.List<String>>();
    /** The group readings started (tests wait for them). */
    static final java.util.List<Thread> GROUP_THREADS = java.util.Collections.synchronizedList(new java.util.ArrayList<Thread>());

    /** `c` run off the screen's thread, waited for `ms` at most: its result, or null when not in time (or failed). */
    static <T> T within(long ms, java.util.concurrent.Callable<T> c) {
        final Object[] got = {null};
        Thread t = new Thread(() -> {
            try {
                got[0] = c.call();
            } catch (Exception ignored) {
                // none
            }
        }, "pulsekit-vaultread");
        t.setDaemon(true);
        t.start();
        try {
            t.join(ms);
        } catch (InterruptedException ignored) {
            // as far as it got
        }
        @SuppressWarnings("unchecked")
        T r = t.isAlive() ? null : (T) got[0];
        return r;
    }

    /** Save as's file name: "WordList_Accessories_results_20261206-1019.txt". */
    static String resultsName(String list) {
        String n = WordLists.shown(list).replaceAll("[^A-Za-z0-9]+", "_").replaceAll("^_|_$", "");
        return "WordList_" + (n.isEmpty() ? "scan" : n) + "_results_" + new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.ROOT).format(new java.util.Date()) + ".txt";
    }

    static android.widget.Spinner spinner(MainActivity app, java.util.List<String> items, String tag) {
        android.widget.Spinner s = new android.widget.Spinner(app);
        s.setTag(tag);
        android.widget.ArrayAdapter<String> a = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        return s;
    }

    /** Skip already processed's list for a folder scanned (its own, not SogniChat's). */
    static String scanKey(String folder) {
        return "wordscan:" + folder;
    }

    /** The folder's text files ({name or path under it, how to read}), its subfolders' too when `deep`. */
    static java.util.List<Object[]> texts(MainActivity app, String folder, boolean deep) {
        java.util.List<Object[]> out = new java.util.ArrayList<Object[]>();
        if (folder.startsWith("content://")) {
            final android.net.Uri tree = android.net.Uri.parse(folder);
            java.util.List<String[]> kids = new java.util.ArrayList<String[]>();
            MidiFolder.listKids(app, n -> n.toLowerCase(java.util.Locale.ROOT).endsWith(".txt"), tree, MidiFolder.startDoc(tree), "", deep, kids, 0);
            for (String[] k : kids) out.add(new Object[] {k[1], android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, k[0])});
        } else {
            walk(new java.io.File(folder), "", deep, out);
        }
        return out;
    }

    static void walk(java.io.File dir, String under, boolean deep, java.util.List<Object[]> out) {
        java.io.File[] fs = dir.listFiles();
        if (fs == null) return;
        java.util.Arrays.sort(fs);
        for (java.io.File f : fs) {
            if (f.isDirectory()) {
                if (deep) walk(f, under + f.getName() + "/", true, out);
            } else if (f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".txt")) out.add(new Object[] {under + f.getName(), f});
        }
    }

    static String read(MainActivity app, Object at) throws Exception {
        if (at instanceof java.io.File) return new String(java.nio.file.Files.readAllBytes(((java.io.File) at).toPath()), "UTF-8");
        java.io.InputStream in = app.getContentResolver().openInputStream((android.net.Uri) at);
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

    /** "Files: 300, unprocessed: 80" for the folder, counted off the screen's thread. */
    static void countTexts(final MainActivity app, final String folder, final boolean deep, final TextView into) {
        if (folder.isEmpty()) {
            into.setText("");
            return;
        }
        into.setText("Counting the files\u2026");
        new Thread(() -> {
            java.util.List<Object[]> all = texts(app, folder, deep);
            java.util.Set<String> done = ChatFolder.done(scanKey(folder));
            int left = 0;
            for (Object[] t : all) if (!done.contains((String) t[0])) left++;
            final String line = "Files: " + all.size() + ", unprocessed: " + left;
            app.runOnUiThread(() -> into.setText(line));
        }, "pulsekit-wordscan-count").start();
    }

    /** The folder's texts scanned (off the screen's thread), the output shown and kept as a log. */
    static void scanFolder(final MainActivity app, final String list, final String folder, final boolean deep, final boolean skip, final String target, final TextView output, final Runnable recount) {
        output.setText("Scanning " + MediaDir.label(folder) + "\u2026");
        new Thread(() -> {
            String said;
            try {
                final java.util.List<Object[]> all = texts(app, folder, deep);
                final java.util.Set<String> done = skip ? ChatFolder.done(scanKey(folder)) : new java.util.HashSet<String>();
                final java.util.Iterator<Object[]> it = all.iterator();
                PromptVault vault = PromptVault.open(app.getFilesDir());
                vault.holdSaves();
                WordLists.Scan s;
                final java.util.List<String> read = new java.util.ArrayList<String>();
                try {
                    s = WordLists.scan(list, () -> {
                        while (it.hasNext()) {
                            Object[] t = it.next();
                            if (done.contains((String) t[0])) continue;
                            try {
                                String text = read(app, t[1]);
                                if (text != null) return new String[] {((String) t[0]).replaceAll("^.*/", ""), text, t[1] instanceof java.io.File ? ((java.io.File) t[1]).getAbsolutePath() : String.valueOf(t[1])};
                            } catch (Exception ignored) {
                                // left out
                            }
                        }
                        return null;
                    }, vault, target, n -> {
                        for (Object[] t : all) if (((String) t[0]).endsWith(n)) {
                            read.add((String) t[0]);
                            break;
                        }
                    }, null);
                } finally {
                    vault.releaseSaves();
                }
                ChatFolder.markDone(scanKey(folder), read);
                WordLists.log(list, MediaDir.label(folder), target, s);
                said = s.summary(list, target) + "\n" + String.join("\n", s.lines) + "\n" + s.namesSaid();
            } catch (Exception ex) {
                said = "Could not scan: " + ex.getMessage();
            }
            final String line = said;
            app.runOnUiThread(() -> {
                importSaid = line;
                output.setText(line);
                if (recount != null) recount.run();
            });
        }, "pulsekit-wordscan").start();
    }

    /** A program's group scanned (each section's prompt as a text): its avatar sections with words into the target's groups. */
    static void scanGroup(final MainActivity app, final String list, final String fromApp, final String group, final String target, final TextView output) {
        output.setText("Scanning " + fromApp + "'s group " + group + "\u2026");
        new Thread(() -> {
            String said;
            try {
                PromptVault vault = PromptVault.open(app.getFilesDir());
                final java.util.List<PromptVault.SogniSection> secs = new java.util.ArrayList<PromptVault.SogniSection>();
                for (PromptVault.SogniSection x : vault.sogniSections(fromApp)) if (SectionCollection.same(group, x.group)) secs.add(x);
                final java.util.Iterator<PromptVault.SogniSection> it = secs.iterator();
                vault.holdSaves();
                WordLists.Scan s;
                try {
                    s = WordLists.scan(list, () -> {
                        if (!it.hasNext()) return null;
                        PromptVault.SogniSection x = it.next();
                        return new String[] {SogniSections.label(x), SectionCollection.formOf(x).prompt};
                    }, vault, target, null, null);
                } finally {
                    vault.releaseSaves();
                }
                WordLists.log(list, fromApp + "'s group " + group, target, s);
                said = s.summary(list, target) + "\n" + String.join("\n", s.lines) + "\n" + s.namesSaid();
            } catch (Exception ex) {
                said = "Could not scan: " + ex.getMessage();
            }
            final String line = said;
            app.runOnUiThread(() -> {
                importSaid = line;
                output.setText(line);
            });
        }, "pulsekit-wordscan-group").start();
    }

    /** The editor: the list's name and words; Save keeps it (by the name given), Save as writes it to a file, Delete removes it. */
    static void edit(final MainActivity app, final String name) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        final EditText title = new EditText(app);
        title.setHint("List name, e.g. Hair colours");
        title.setSingleLine(true);
        title.setTag("wordlist-name");
        title.setText(name == null ? "" : name);
        col.addView(title, new LinearLayout.LayoutParams(-1, -2));
        // Main category: where the words are looked for: the avatar section, the background section (places, light), the action text or the whole answer.
        col.addView(app.text(WordLists.CATEGORY + ": the part its words are looked for in", 12, false));
        final java.util.List<String> partLabels = java.util.Arrays.asList(WordLists.PART_LABELS);
        final android.widget.Spinner part = spinner(app, partLabels, "wordlist-part");
        part.setSelection(java.util.Arrays.asList(WordLists.PARTS).indexOf(name == null ? WordLists.TAB_PARTS[tab] : WordLists.part(name)));
        col.addView(part, new LinearLayout.LayoutParams(-1, -2));
        final EditText words = new EditText(app);
        words.setHint("One word per line:\nblond\nbrunette\nredhead\n\nA phrase left out, \"-\" before it:\nBow = bow, hair bow, -cupid's bow");
        words.setMinLines(8);
        words.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        words.setTag("wordlist-words");
        // (Its "@background" line is the choice above, not shown among the words.)
        words.setText(name == null ? "" : WordLists.withPart(WordLists.text(name), WordLists.AVATAR));
        col.addView(words, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = app.row();
        // Synonyms: words ticked into one group ("Red hair = redhead, red-head, red-haired"); Folder import: texts scanned into the groups.
        TextView syn = app.outline("Synonyms", false, v -> synonyms(app, words));
        syn.setTag("wordlist-synonyms");
        row.addView(syn);
        TextView imp = app.outline("Folder import", false, v -> {
            String n = title.getText().toString().trim();
            if (n.isEmpty()) {
                android.widget.Toast.makeText(app, "Give the list a name first", 0).show();
                return;
            }
            // (Kept as it is now: the scan reads the list.)
            WordLists.save(n, WordLists.withPart(words.getText().toString(), WordLists.PARTS[Math.max(0, part.getSelectedItemPosition())]));
            folderImport(app, n);
        });
        imp.setTag("wordlist-import");
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-2, -2);
        ilp.leftMargin = app.dp(6);
        row.addView(imp, ilp);
        TextView saveAs = app.outline("Save as", false, v -> SaveText.save(app, WordLists.fileName(title.getText().toString().isEmpty() ? "wordlist" : title.getText().toString()), WordLists.withPart(words.getText().toString(), WordLists.PARTS[Math.max(0, part.getSelectedItemPosition())])));
        saveAs.setTag("wordlist-save-as");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.leftMargin = app.dp(6);
        row.addView(saveAs, slp);
        if (name != null) {
            TextView del = app.outline("Delete", false, v -> new AlertDialog.Builder(app).setTitle("Delete " + name + "?")
                .setPositiveButton("Delete", (d, w) -> {
                    WordLists.delete(name);
                    if (editor != null) editor.dismiss();
                    app.setNow("Word list " + name + " deleted");
                    show(app);
                }).setNegativeButton("Cancel", null).show());
            del.setTag("wordlist-delete");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = app.dp(6);
            row.addView(del, lp);
        }
        row.setPadding(0, app.dp(6), 0, 0);
        android.widget.HorizontalScrollView rowScroll = new android.widget.HorizontalScrollView(app);
        rowScroll.addView(row);
        col.addView(rowScroll);
        ScrollView sv = new ScrollView(app);
        sv.addView(col);
        editor = new AlertDialog.Builder(app).setTitle(name == null ? "New word list" : name).setView(sv)
            .setPositiveButton("Save", null)
            .setNegativeButton("Close", (d, w) -> show(app)).create();
        editor.setOnShowListener(d -> editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = title.getText().toString().trim();
            if (n.isEmpty()) {
                app.setNow("Word list: give it a name first");
                android.widget.Toast.makeText(app, "Give the list a name first", 0).show();
                return;
            }
            // Renamed: the old name's file goes.
            if (name != null && !name.equals(n)) WordLists.delete(name);
            boolean ok = WordLists.save(n, WordLists.withPart(words.getText().toString(), WordLists.PARTS[Math.max(0, part.getSelectedItemPosition())]));
            app.setNow(ok ? "Word list " + n + " saved (" + WordLists.count(n) + " words)" : "Word list " + n + " could not be saved");
            android.widget.Toast.makeText(app, ok ? "Saved" : "Could not be saved", 0).show();
            if (ok) {
                editor.dismiss();
                show(app);
            }
        }));
        editor.show();
    }
}
