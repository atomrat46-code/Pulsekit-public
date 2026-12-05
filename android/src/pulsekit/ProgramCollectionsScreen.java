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

    static void show(final MainActivity app) {
        java.util.List<String> apps = new java.util.ArrayList<String>();
        for (String p : PyJavRecent.programs(PyJavRecent.load(app.getFilesDir()))) {
            String a = SogniSections.app(p);
            if (!apps.contains(a)) apps.add(a);
        }
        // (The programs with sections saved too, recent or not.)
        PromptVault vault = null;
        try {
            vault = PromptVault.open(app.getFilesDir());
            for (String a : vault.sogniSectionApps()) if (!apps.contains(a)) apps.add(a);
        } catch (Exception ignored) {
            // the recent ones
        }
        // The virtual programs (Autosend, Autosend2): their sections and groups too.
        for (String a : VirtualPrograms.ALL) if (!apps.contains(a)) apps.add(a);
        shownApps = apps;
        final java.util.List<String> labels = new java.util.ArrayList<String>();
        for (String a : apps) {
            int groups = 0;
            try {
                if (vault != null) groups = SogniSections.groupNames(vault.sogniSections(a)).size();
            } catch (Exception ignored) {
                // 0
            }
            labels.add(VirtualPrograms.label(a) + " (" + groups + ")");
        }
        LinearLayout col = app.col();
        col.setPadding(app.dp(8), app.dp(4), app.dp(8), 0);
        if (apps.isEmpty()) {
            col.addView(app.text("No programs yet: PyJav's recent programs are listed here.", 14, false));
            last = new AlertDialog.Builder(app).setTitle(TITLE).setView(col).setPositiveButton("Close", null).show();
            return;
        }
        final android.widget.Spinner pick = new android.widget.Spinner(app);
        pick.setTag("program-collections-pick");
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<String>(app, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        pick.setAdapter(adapter);
        col.addView(pick, new LinearLayout.LayoutParams(-1, -2));
        final FrameLayout under = new FrameLayout(app);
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
        pick.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                fill[0].run();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        fill[0].run();
        // Export (all the program's sections, a folder for each group, in a zip) and Import (such a zip back): bottom left.
        last = new AlertDialog.Builder(app).setTitle(TITLE).setView(col).setPositiveButton("Close", null)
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
}
