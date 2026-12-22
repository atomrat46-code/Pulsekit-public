package pulsekit;

import android.app.AlertDialog;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * File > Program Section Collections: PyJav's recent programs in a list ("SogniPadd (12)": its groups); the one picked
 * shows its Section Collection under the list (as SC does), again for each program picked.
 */
final class ProgramCollectionsScreen {
    private ProgramCollectionsScreen() {
    }

    static final String TITLE = "Program Section Collections";
    /** The window shown last, and the list's program names (the tests). */
    static AlertDialog last;
    static java.util.List<String> shownApps;
    static volatile String importSaid;

    /** Import: a zip of sections (Export's: a folder for each group) into the program's groups, off the screen's thread; the same text there already: not again. */
    static void importZip(final MainActivity app, final String a, final java.io.File zip, final Runnable after) {
        app.setNow("Importing " + zip.getName() + "\u2026");
        new Thread(() -> {
            String said;
            try {
                PromptVault vault = PromptVault.open(app.getFilesDir());
                vault.holdSaves();
                int[] n;
                try (java.io.InputStream in = new java.io.FileInputStream(zip)) {
                    n = SectionCollection.unzip(vault, a, in);
                } finally {
                    vault.releaseSaves();
                }
                said = zip.getName() + " into " + a + ": " + n[0] + " added, " + n[1] + " there already";
            } catch (Exception ex) {
                said = "Could not import " + zip.getName() + ": " + ex.getMessage();
            }
            final String line = said;
            app.runOnUiThread(() -> {
                importSaid = line;
                app.setNow(line);
                android.widget.Toast.makeText(app, line, android.widget.Toast.LENGTH_LONG).show();
                if (after != null) after.run();
            });
        }, "pulsekit-sections-import").start();
    }

    /** Action Collections / Background Collections (Utils): the table's own page, its program alone. */
    static void showTable(final MainActivity app, final String table) {
        only = table;
        show(app);
    }

    /** The one program shown (a table's page), or null: every program. */
    static String only;

    static void show(final MainActivity app) {
        // (The database opened off the screen's thread: another thread opening or saving a big library held it, and the
        // screen waiting made Android close Pulsekit. Opened in time: shown at once; else when it is open.)
        if (PromptVault.ready(app.getFilesDir()) == null) {
            Boolean opened = WordListsScreen.within(WordListsScreen.VAULT_WAIT, () -> PromptVault.open(app.getFilesDir()) != null);
            if (opened == null) {
                app.setNow("Opening the database\u2026 (" + TITLE + " shows when it is open)");
                new Thread(() -> {
                    try {
                        PromptVault.open(app.getFilesDir());
                    } catch (Exception ignored) {
                        // shown with the recent programs only
                    }
                    app.runOnUiThread(() -> showNow(app));
                }, "pulsekit-collections-open").start();
                return;
            }
        }
        showNow(app);
    }

    /** The program picked last in this window (opened with it next time). */
    static final String LAST_PROGRAM = "collectionsProgram";

    /** Where the window opens: `last` when it is listed, else the first program with groups, else the first. */
    static int startAt(java.util.List<String> apps, java.util.List<Integer> groups, String last) {
        if (last != null && apps.indexOf(last) >= 0) return apps.indexOf(last);
        for (int i = 0; i < apps.size() && i < groups.size(); i++) if (groups.get(i) > 0) return i;
        return 0;
    }

    static void showNow(final MainActivity app) {
        final String table = only;
        only = null;
        final String title = table == null ? TITLE : PromptVault.ACTION_APP.equals(table) ? SectionCollection.ACTION_COLLECTIONS
            : PromptVault.FRAMING_APP.equals(table) ? SectionCollection.FRAMING_COLLECTIONS : PromptVault.CAMERA_APP.equals(table) ? SectionCollection.CAMERA_COLLECTIONS
            : PromptVault.POSE_APP.equals(table) ? SectionCollection.POSE_COLLECTIONS
            : PromptVault.ADDITIONAL_APP.equals(table) ? SectionCollection.ADDITIONAL_COLLECTIONS
            : PromptVault.FILM_APP.equals(table) ? SectionCollection.FILM_COLLECTIONS
            : SectionCollection.BACKGROUND_COLLECTIONS;
        // (The Framing table's first framings, Full body and Portrait, put in when it has none.)
        if (PromptVault.FRAMING_APP.equals(table)) AvatarGroups.ensureFramings();
        java.util.List<String> apps = new java.util.ArrayList<String>();
        if (table == null) for (String p : PyJavRecent.programs(PyJavRecent.load(app.getFilesDir()))) {
            String a = SogniSections.app(p);
            if (!apps.contains(a)) apps.add(a);
        }
        // (The programs with sections saved too, recent or not.)
        PromptVault vault = null;
        try {
            vault = PromptVault.open(app.getFilesDir());
            // (The Action and Background tables: their own pages under Utils.)
            if (table == null) for (String a : vault.sogniSectionApps()) if (!apps.contains(a) && !SectionCollection.isTable(a)) apps.add(a);
        } catch (Exception ignored) {
            // the recent ones
        }
        // The virtual programs (Autosend, Autosend2): their sections and groups too.
        if (table == null) {
            for (String a : VirtualPrograms.ALL) if (!apps.contains(a)) apps.add(a);
        } else apps.add(table);
        shownApps = apps;
        final java.util.List<String> labels = new java.util.ArrayList<String>();
        final java.util.List<Integer> groupCounts = new java.util.ArrayList<Integer>();
        for (String a : apps) {
            int groups = 0;
            try {
                if (vault != null) groups = SogniSections.groupNames(vault.sogniSections(a)).size();
            } catch (Exception ignored) {
                // 0
            }
            labels.add(VirtualPrograms.label(a) + " (" + groups + ")");
            groupCounts.add(groups);
        }
        LinearLayout col = app.col();
        col.setPadding(app.dp(8), app.dp(4), app.dp(8), 0);
        if (apps.isEmpty()) {
            col.addView(app.text("No programs yet: PyJav's recent programs are listed here.", 14, false));
            last = new AlertDialog.Builder(app).setTitle(title).setView(col).setPositiveButton("Close", null).show();
            return;
        }
        final android.widget.Spinner pick = new android.widget.Spinner(app);
        pick.setTag("program-collections-pick");
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        pick.setAdapter(adapter);
        // The program picked last here; none yet (or gone): the first one with groups.
        pick.setSelection(table != null ? 0 : startAt(apps, groupCounts, app.getSharedPreferences("pulsekit", 0).getString(LAST_PROGRAM, null)));
        col.addView(pick, new LinearLayout.LayoutParams(-1, -2));
        // Extract all groups: each group of the program picked in a zip of its own, into a folder.
        final java.util.List<String> appsE = apps;
        android.widget.TextView extract = app.outline(EXTRACT, false, v -> extractAll(app, appsE.get(Math.max(0, pick.getSelectedItemPosition()))));
        extract.setTag("program-collections-extract");
        LinearLayout tools = app.row();
        tools.addView(extract);
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-2, -2);
        el.topMargin = app.dp(4);
        el.bottomMargin = app.dp(4);
        col.addView(tools, el);
        final FrameLayout under = new FrameLayout(app);
        final Runnable[] refill = new Runnable[1];
        // Keep newest versions: in every group of the program, an answer's older sections (rescans) deleted, asked first.
        android.widget.TextView older = app.outline(OLDER, false, v -> keepNewest(app, appsE.get(Math.max(0, pick.getSelectedItemPosition())), () -> {
            if (refill[0] != null) refill[0].run();
        }));
        older.setTag("program-collections-older");
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-2, -2);
        ol.leftMargin = app.dp(6);
        tools.addView(older, ol);
        // Rem. all dupl.: every group's sections with the same prompt as an older one there, deleted (asked first).
        android.widget.TextView dupl = app.outline(DUPL, false, v -> removeDuplicates(app, appsE.get(Math.max(0, pick.getSelectedItemPosition())), () -> {
            if (refill[0] != null) refill[0].run();
        }));
        dupl.setTag("program-collections-duplicates");
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-2, -2);
        dl.leftMargin = app.dp(6);
        tools.addView(dupl, dl);
        // Rescan all (every page: a program's with the Avatar tab's lists, the tables' with their tab's): its entries sorted by word lists.
        {
            android.widget.TextView all = app.outline(SectionCollection.RESCAN_ALL, false, v -> rescanAll(app, appsE.get(Math.max(0, pick.getSelectedItemPosition())), () -> {
                if (refill[0] != null) refill[0].run();
            }));
            all.setTag("program-collections-rescan-all");
            // (Its own row: the three above fill the width.)
            LinearLayout tools2 = app.row();
            tools2.addView(all);
            col.addView(tools2, new LinearLayout.LayoutParams(-2, -2));
        }
        under.setTag("program-collections-view");
        col.addView(under, new LinearLayout.LayoutParams(-1, 0, 1f));
        final java.util.List<String> appsF = apps;
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            under.removeAllViews();
            String a = appsF.get(Math.max(0, pick.getSelectedItemPosition()));
            SectionCollectionScreen sc = SectionCollectionScreen.embedded(app, a);
            if (sc.root.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) sc.root.getParent()).removeView(sc.root);
            under.addView(sc.root, new FrameLayout.LayoutParams(-1, -1));
        };
        refill[0] = () -> fill[0].run();
        pick.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                if (table == null && position >= 0 && position < appsF.size()) app.getSharedPreferences("pulsekit", 0).edit().putString(LAST_PROGRAM, appsF.get(position)).apply();
                fill[0].run();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        fill[0].run();
        // Export (all the program's sections, a folder for each group, in a zip) and Import (such a zip back): bottom left.
        last = new AlertDialog.Builder(app).setTitle(title).setView(col).setPositiveButton("Close", null)
            .setNeutralButton("Export", null).create();
        last.setOnShowListener(d -> {
            android.widget.Button export = last.getButton(AlertDialog.BUTTON_NEUTRAL);
            export.setTag("program-collections-export");
            export.setOnClickListener(v -> {
                String a = appsF.get(Math.max(0, pick.getSelectedItemPosition()));
                try {
                    SectionCollectionScreen.exportZip(app, a, "all", PromptVault.open(app.getFilesDir()).sogniSections(a));
                } catch (Exception ex) {
                    app.setNow("Could not export: " + ex.getMessage());
                }
            });
            if (export.getParent() instanceof android.view.ViewGroup) {
                android.widget.Button imp = new android.widget.Button(app, null, android.R.attr.buttonBarButtonStyle);
                imp.setText("Import");
                imp.setTag("program-collections-import");
                imp.setOnClickListener(v -> MediaBrowser.choose(app, (n, f) -> importZip(app, appsF.get(Math.max(0, pick.getSelectedItemPosition())), f, fill[0]), null));
                android.view.ViewGroup bar = (android.view.ViewGroup) export.getParent();
                bar.addView(imp, bar.indexOfChild(export) + 1);
            }
        });
        last.show();
        android.util.DisplayMetrics m = app.getResources().getDisplayMetrics();
        if (last.getWindow() != null) last.getWindow().setLayout((int) (m.widthPixels * 0.98), (int) (m.heightPixels * 0.9));
    }

    /** What Rescan all said last, and its question (the tests). */
    static volatile String rescanSaid;
    static AlertDialog rescanAsk;

    /** Rescan all's choice dialogs (the tests): the word list, then where. */
    static AlertDialog rescanPick;

    /** Rescan all: the word list (all the tab's or one), where (Unsorted only or every group), asked, then sorted off the screen's thread. */
    static void rescanAll(final MainActivity app, final String table, final Runnable after) {
        final java.util.List<String> lists = SectionCollection.rescanLists(table);
        if (lists.isEmpty()) {
            try {
                rescanSaid = SectionCollection.rescanAll(PromptVault.open(app.getFilesDir()), table);
            } catch (Exception ex) {
                rescanSaid = "Could not rescan: " + ex.getMessage();
            }
            app.setNow(rescanSaid);
            android.widget.Toast.makeText(app, rescanSaid, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        final java.util.List<String> choices = new java.util.ArrayList<String>();
        choices.add(SectionCollection.allListsLabel(table));
        choices.addAll(lists);
        rescanPick = new AlertDialog.Builder(app).setTitle(SectionCollection.RESCAN_ALL + ": " + table + " \u00b7 which word list?").setItems(choices.toArray(new String[0]), (d, w) -> {
            final java.util.List<String> use = w == 0 ? lists : java.util.Collections.singletonList(choices.get(w));
            final String[] where = {SectionCollection.RESCAN_UNSORTED, SectionCollection.RESCAN_EVERY_GROUP};
            rescanPick = new AlertDialog.Builder(app).setTitle(SectionCollection.RESCAN_ALL + ": which entries?").setItems(where, (d2, w2) -> {
                final boolean every = w2 == 1;
                rescanAsk = new AlertDialog.Builder(app).setTitle(SectionCollection.RESCAN_ALL + ": " + table).setMessage(SectionCollection.rescanAllAsk(table, use, every))
                    .setPositiveButton(SectionCollection.RESCAN_ALL, (d3, w3) -> {
                        app.setNow("Rescanning " + table + "\u2026");
                        new Thread(() -> {
                            String said;
                            try {
                                said = SectionCollection.rescanAll(PromptVault.open(app.getFilesDir()), table, use, every);
                            } catch (Exception ex) {
                                said = "Could not rescan: " + ex.getMessage();
                            }
                            final String line = said;
                            app.runOnUiThread(() -> {
                                rescanSaid = line;
                                app.setNow(line);
                                new AlertDialog.Builder(app).setTitle(SectionCollection.RESCAN_ALL).setMessage(line).setPositiveButton("OK", null).show();
                                if (after != null) after.run();
                            });
                        }, "pulsekit-rescan-all").start();
                    }).setNegativeButton("Cancel", null).show();
            }).setNegativeButton("Cancel", null).show();
        }).setNegativeButton("Cancel", null).show();
    }

    static final String EXTRACT = "Extract all";
    static final String OLDER = "Keep newest";
    static final String DUPL = "Rem. all dupl.";
    /** What Rem. all dupl. said last, and its question (the tests). */
    static volatile String duplSaid;
    static AlertDialog duplAsk;

    /** Every group of `program`: sections with the same prompt as an older one there counted, then deleted when asked (the oldest kept). */
    static void removeDuplicates(final MainActivity app, final String program, final Runnable after) {
        app.setNow("Looking for duplicates in " + program + "'s groups\u2026");
        new Thread(() -> {
            final PromptVault v;
            final java.util.List<PromptVault.SogniSection> dupl;
            try {
                v = PromptVault.open(app.getFilesDir());
                dupl = SectionCollection.duplicatesInGroups(v.sogniSections(program));
            } catch (Exception ex) {
                final String why = "Could not read the groups: " + ex.getMessage();
                app.runOnUiThread(() -> app.setNow(why));
                return;
            }
            final java.util.Set<String> groups = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
            for (PromptVault.SogniSection x : dupl) groups.add(x.group == null ? "" : x.group);
            app.runOnUiThread(() -> {
                if (dupl.isEmpty()) {
                    duplSaid = program + ": no duplicates in its groups";
                    app.setNow(duplSaid);
                    android.widget.Toast.makeText(app, duplSaid, 0).show();
                    return;
                }
                duplAsk = new AlertDialog.Builder(app).setTitle(DUPL + " \u00b7 " + program)
                    .setMessage(dupl.size() + (dupl.size() == 1 ? " section is a duplicate" : " sections are duplicates") + " in " + groups.size() + (groups.size() == 1 ? " group" : " groups")
                        + " (the same prompt as an older section there). Delete them, the oldest of each kept?")
                    .setPositiveButton("Delete", (d, w) -> new Thread(() -> {
                        final int n = SectionCollectionScreen.deleteAll(v, dupl);
                        app.runOnUiThread(() -> {
                            duplSaid = program + ": " + n + (n == 1 ? " duplicate" : " duplicates") + " deleted from " + groups.size() + (groups.size() == 1 ? " group" : " groups");
                            app.setNow(duplSaid);
                            android.widget.Toast.makeText(app, duplSaid, 1).show();
                            if (after != null) after.run();
                        });
                    }, "pulsekit-duplicates").start())
                    .setNegativeButton("Cancel", null).show();
            });
        }, "pulsekit-duplicates").start();
    }
    /** What Keep newest versions said last (the tests). */
    static volatile String olderSaid;

    /** Every group of `program`: the older versions of its answers (a rescan stored them again) counted, then deleted when asked. */
    static void keepNewest(final MainActivity app, final String program, final Runnable after) {
        app.setNow("Looking for older versions in " + program + "'s groups\u2026");
        new Thread(() -> {
            java.util.List<PromptVault.SogniSection> older;
            final PromptVault v;
            try {
                v = PromptVault.open(app.getFilesDir());
                older = SectionCollection.olderVersions(v.sogniSections(program));
            } catch (Exception ex) {
                final String why = "Could not read the groups: " + ex.getMessage();
                app.runOnUiThread(() -> app.setNow(why));
                return;
            }
            final java.util.List<PromptVault.SogniSection> gone = older;
            final java.util.Set<String> groups = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
            for (PromptVault.SogniSection x : gone) groups.add(x.group == null ? "" : x.group);
            app.runOnUiThread(() -> {
                if (gone.isEmpty()) {
                    olderSaid = program + ": one version of each answer in every group already";
                    app.setNow(olderSaid);
                    android.widget.Toast.makeText(app, olderSaid, 0).show();
                    return;
                }
                last2 = new AlertDialog.Builder(app).setTitle(OLDER + " \u00b7 " + program)
                    .setMessage(gone.size() + (gone.size() == 1 ? " older version" : " older versions") + " of answers in " + groups.size() + (groups.size() == 1 ? " group" : " groups")
                        + " (a rescan stored the answer again with its newer text). Delete them, the newest of each answer kept?")
                    .setPositiveButton("Delete", (d, w) -> new Thread(() -> {
                        final int n = SectionCollectionScreen.deleteAll(v, gone);
                        app.runOnUiThread(() -> {
                            olderSaid = program + ": " + n + (n == 1 ? " older version" : " older versions") + " deleted from " + groups.size() + (groups.size() == 1 ? " group" : " groups");
                            app.setNow(olderSaid);
                            android.widget.Toast.makeText(app, olderSaid, 1).show();
                            if (after != null) after.run();
                        });
                    }, "pulsekit-older-versions").start())
                    .setNegativeButton("Cancel", null).show();
            });
        }, "pulsekit-older-versions").start();
    }

    /** The Keep newest versions question (the tests). */
    static AlertDialog last2;
    /** Extract all groups' window and what its status said last (the tests). */
    static AlertDialog extractWin;
    static volatile String extractSaid = "";
    static volatile Thread extractThread;

    /**
     * Extract all groups: a folder (Browse, or a name typed: a new folder under Download), then Extract: each group of
     * `program` in a zip of its own (as a group's Export makes it), one after another, the status saying which.
     */
    static void extractAll(final MainActivity app, final String program) {
        LinearLayout col = app.col();
        col.setPadding(app.dp(16), app.dp(8), app.dp(16), 0);
        col.addView(app.text("Every group of " + program + " is zipped (its sections, as a group's Export makes them).", 13, false));
        // One zip for each group, or every group in one zip (a folder for each group inside: one file to move to a computer).
        final android.widget.RadioGroup how = new android.widget.RadioGroup(app);
        final android.widget.RadioButton each = new android.widget.RadioButton(app), one = new android.widget.RadioButton(app);
        each.setText(EACH_ZIP);
        each.setTag("extract-each");
        each.setId(android.view.View.generateViewId());
        one.setText(ONE_ZIP);
        one.setTag("extract-one");
        one.setId(android.view.View.generateViewId());
        how.addView(each);
        how.addView(one);
        how.check(oneZip ? one.getId() : each.getId());
        how.setOnCheckedChangeListener((g, id) -> oneZip = id == one.getId());
        col.addView(how);
        final String[] folder = {""};
        final android.widget.TextView where = app.text("No folder picked: a new folder of the name below is made under Download", 12, false);
        where.setTag("extract-folder");
        android.widget.TextView browse = app.outline("Browse", false, v -> MediaBrowser.chooseFolder(app, got -> {
            folder[0] = got == null ? "" : got;
            where.setText(folder[0].isEmpty() ? "No folder picked" : "Into " + MediaDir.label(folder[0]));
        }, null));
        browse.setTag("extract-browse");
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
        bl.topMargin = app.dp(8);
        col.addView(browse, bl);
        col.addView(where);
        final android.widget.EditText name = new android.widget.EditText(app);
        name.setSingleLine(true);
        name.setHint("Or a new folder's name (under Download)");
        name.setText(program + "-groups");
        name.setTag("extract-name");
        col.addView(name);
        final android.widget.TextView status = app.text("", 13, false);
        status.setTag("extract-status");
        col.addView(status);
        android.widget.ScrollView sv = new android.widget.ScrollView(app);
        sv.addView(col);
        extractWin = new AlertDialog.Builder(app).setTitle(EXTRACT + " \u00b7 " + program).setView(sv).setPositiveButton("Extract", null).setNegativeButton("Close", null).create();
        extractWin.setOnShowListener(d -> {
            final android.widget.Button go = extractWin.getButton(AlertDialog.BUTTON_POSITIVE);
            go.setTag("extract-go");
            go.setOnClickListener(v -> {
                final String typed = name.getText().toString().trim().replaceAll("[\\\\/:*?\"<>|]+", "_");
                final String[] origin;
                final String sub;
                if (!folder[0].isEmpty()) {
                    origin = MediaBrowser.originOf(folder[0]);
                    sub = null;
                } else if (!typed.isEmpty()) {
                    origin = new String[] {"", MediaBrowser.DOWNLOADS};
                    sub = typed;
                } else {
                    extractSaid = "Browse for a folder, or type a new folder's name";
                    status.setText(extractSaid);
                    return;
                }
                go.setEnabled(false);
                final boolean together = oneZip;
                extractThread = new Thread(() -> {
                    if (together) extractOne(app, program, origin, sub, status, go);
                    else extract(app, program, origin, sub, status, go);
                }, "pulsekit-extract-groups");
                extractThread.start();
            });
        });
        extractWin.show();
    }

    static final String EACH_ZIP = "A zip for each group", ONE_ZIP = "All groups in one zip (a folder for each group inside)";
    /** Extract all's choice: every group in one zip (kept for the next time). */
    static volatile boolean oneZip;

    /** Every group of `program` in one zip, a folder for each (Import and desktop Avatar_Randomizer's Groups zip read it). */
    static void extractOne(final MainActivity app, String program, String[] origin, String sub, final android.widget.TextView status, final android.widget.Button go) {
        final java.util.function.Consumer<String> say = line -> {
            extractSaid = line;
            app.runOnUiThread(() -> status.setText(line));
        };
        try {
            java.util.List<PromptVault.SogniSection> all = PromptVault.open(app.getFilesDir()).sogniSections(program);
            java.util.List<PromptVault.SogniSection> grouped = new java.util.ArrayList<PromptVault.SogniSection>();
            for (PromptVault.SogniSection s : all) if (s.group != null && !s.group.trim().isEmpty()) grouped.add(s);
            if (grouped.isEmpty()) {
                say.accept(program + " has no groups");
                return;
            }
            int groups = SogniSections.groupNames(all).size();
            say.accept("Zipping " + groups + " groups (" + grouped.size() + " sections)\u2026");
            String file = program.replaceAll("[\\\\/:*?\"<>|\\s]+", "_") + "-all-groups-sections.zip";
            // (Written straight into the file: a big program's zip, 146 MB, did not fit in memory as one array.)
            final long[] size = {0};
            String at = MediaBrowser.saveInto(app, origin, sub, file, "application/zip", out -> {
                java.io.OutputStream counted = new java.io.FilterOutputStream(out) {
                    @Override
                    public void write(byte[] b, int off, int len) throws java.io.IOException {
                        out.write(b, off, len);
                        size[0] += len;
                    }

                    @Override
                    public void close() throws java.io.IOException {
                        out.flush();
                    }
                };
                SectionCollection.zipTo(grouped, counted);
            });
            say.accept("Done: " + groups + " groups (" + grouped.size() + " sections) in one zip, " + (size[0] / 1024) + " KB" + (at == null ? "" : ": " + at));
        } catch (Exception ex) {
            say.accept("Stopped: " + ex.getMessage());
        } finally {
            app.runOnUiThread(() -> go.setEnabled(true));
        }
    }

    static void extract(final MainActivity app, String program, String[] origin, String sub, final android.widget.TextView status, final android.widget.Button go) {
        final java.util.function.Consumer<String> say = line -> {
            extractSaid = line;
            app.runOnUiThread(() -> status.setText(line));
        };
        int done = 0, sections = 0;
        String at = null;
        try {
            java.util.List<PromptVault.SogniSection> all = PromptVault.open(app.getFilesDir()).sogniSections(program);
            java.util.List<String> groups = SogniSections.groupNames(all);
            // The sections by group in one pass, the group's name in any case ("Brown hair" and an older "brown hair" are one
            // group: compared exactly, the zip had only the sections spelled as its name).
            java.util.Map<String, java.util.List<PromptVault.SogniSection>> byGroup = new java.util.HashMap<String, java.util.List<PromptVault.SogniSection>>();
            for (PromptVault.SogniSection s : all) {
                String k = s.group == null ? "" : s.group.trim().toLowerCase(java.util.Locale.ROOT);
                if (k.isEmpty()) continue;
                java.util.List<PromptVault.SogniSection> l = byGroup.get(k);
                if (l == null) byGroup.put(k, l = new java.util.ArrayList<PromptVault.SogniSection>());
                l.add(s);
            }
            if (groups.isEmpty()) {
                say.accept(program + " has no groups");
                return;
            }
            for (int i = 0; i < groups.size(); i++) {
                String g = groups.get(i);
                say.accept("Zipping " + (i + 1) + " of " + groups.size() + ": " + g + "\u2026");
                java.util.List<PromptVault.SogniSection> secs = byGroup.get(g.trim().toLowerCase(java.util.Locale.ROOT));
                if (secs == null || secs.isEmpty()) continue;
                byte[] z = SectionCollection.zip(secs);
                String file = (program + "-" + g).replaceAll("[\\\\/:*?\"<>|\\s]+", "_") + "-sections.zip";
                at = MediaBrowser.saveInto(app, origin, sub, file, "application/zip", z);
                done++;
                sections += secs.size();
            }
            say.accept("Done: " + done + (done == 1 ? " group" : " groups") + " (" + sections + " sections) zipped" + (at == null ? "" : ", the last as " + at));
        } catch (Exception ex) {
            say.accept("Stopped after " + done + (done == 1 ? " group" : " groups") + ": " + ex.getMessage());
        } finally {
            app.runOnUiThread(() -> go.setEnabled(true));
        }
    }
}
