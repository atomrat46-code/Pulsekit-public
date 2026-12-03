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
        shownApps = apps;
        final java.util.List<String> labels = new java.util.ArrayList<String>();
        for (String a : apps) {
            int groups = 0;
            try {
                if (vault != null) groups = SogniSections.groupNames(vault.sogniSections(a)).size();
            } catch (Exception ignored) {
                // 0
            }
            labels.add(a + " (" + groups + ")");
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
        last = new AlertDialog.Builder(app).setTitle(TITLE).setView(col).setPositiveButton("Close", null).show();
        android.util.DisplayMetrics m = app.getResources().getDisplayMetrics();
        if (last.getWindow() != null) last.getWindow().setLayout((int) (m.widthPixels * 0.98), (int) (m.heightPixels * 0.9));
    }
}
