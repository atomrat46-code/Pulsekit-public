package pulsekit;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Section Collection (Browse sections' SC) on the phone: the program's groups on the left (Add new at
 * the top; each with (n) and + to open its sections; held: Delete, Rename), a line, then the sections
 * in no group on the right (Add new section at the top right; each its text in a box, its name above;
 * held: Save, Delete, Move into group, Edit name). A section's ☰ dragged onto a group puts it there; on
 * the left, a section's ☰ is dragged onto another group. Close at the bottom right.
 */
final class SectionCollectionScreen {
  private final Activity activity;
  private final String app;
  /** The LoRAs the Params have now (Add new section lists them first), or "". */
  private final String lorasNow;
  final LinearLayout left;
  final LinearLayout right;
  final AlertDialog dialog;
  /** The groups open (+ pressed), by name in lower case. */
  final Set<String> open = new HashSet<String>();
  /** The group picked with a tap on its name (Import sections from folder puts the sections in it); null: none. */
  String selected;
  /** Import sections from folder's request (the system's folder picker), and the window it is for. */
  static final int IMPORT_DIR = 114;
  static SectionCollectionScreen importing;
  /** The tests: the group when none is selected (else asked), and what Import said. */
  static String importGroup;
  static volatile String importSaid = "";

  /** The window shown last, its menu and the question asked last (the tests). */
  static SectionCollectionScreen last;
  /** The menu shown last (a list: a section's or a group's, or Move into group's groups), the full view shown last. */
  static AlertDialog lastMenu, lastFull, lastEdit;
  static AlertDialog lastAsk;

  /** The program's other rows a section keeps (Aspect, Width, Height...), from its Params; may be none. */
  private final List<ProgramParams.Param> extras;

  private SectionCollectionScreen(Activity activity, String app, String lorasNow, List<ProgramParams.Param> ps, final Runnable closed) {
    this.activity = activity;
    this.app = app;
    this.extras = SectionCollection.extraRows(ps);
    this.lorasNow = lorasNow == null ? "" : lorasNow;
    LinearLayout root = new LinearLayout(activity);
    root.setOrientation(LinearLayout.HORIZONTAL);
    // Left: Add new, then the groups (scrolled).
    LinearLayout leftSide = new LinearLayout(activity);
    leftSide.setOrientation(LinearLayout.VERTICAL);
    android.widget.Button addGroup = button(SectionCollection.ADD_GROUP, "sc-add-group");
    addGroup.setOnClickListener(v -> this.addGroup());
    leftSide.addView(addGroup, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    android.widget.Button importDir = button(SectionCollection.IMPORT, "sc-import");
    importDir.setOnClickListener(v -> this.importFolder());
    leftSide.addView(importDir, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    // Search: the groups whose name has the words, and the groups with sections that have them (only those shown).
    LinearLayout find = new LinearLayout(activity);
    find.setOrientation(LinearLayout.HORIZONTAL);
    // (The recent search terms listed when the field is tapped.)
    final android.widget.AutoCompleteTextView term = this.termField("sc-search-term");
    find.addView(term, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    android.widget.Button go = button("\uD83D\uDD0D", "sc-search");
    go.setOnClickListener(v -> {
      this.searchTerm = term.getText().toString().trim();
      this.remember(term, this.searchTerm);
      term.dismissDropDown();
      this.refresh();
    });
    term.setOnEditorActionListener((v, id, ev) -> {
      go.performClick();
      return true;
    });
    find.addView(go, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    leftSide.addView(find, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    // Where the search looks: groups' names and sections, groups' names only (light), or sections only.
    final android.widget.Button where = button(SectionCollection.searchInLabel(), "sc-search-in");
    where.setAllCaps(false);
    where.setOnClickListener(v -> {
      List<Runnable> does = new java.util.ArrayList<Runnable>();
      for (int k = 0; k < SectionCollection.SEARCH_IN.length; k++) {
        final int in = k;
        does.add(() -> {
          SectionCollection.searchIn = in;
          where.setText(SectionCollection.searchInLabel());
          if (!this.searchTerm.isEmpty()) this.refresh();
        });
      }
      this.menu("Search in", java.util.Arrays.asList(SectionCollection.SEARCH_IN), does);
    });
    leftSide.addView(where, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    this.left = new LinearLayout(activity);
    this.left.setOrientation(LinearLayout.VERTICAL);
    ScrollView ls = new ScrollView(activity);
    ls.addView(this.left);
    leftSide.addView(ls, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
    // The line between them.
    View line = new View(activity);
    line.setBackgroundColor(0xFF888888);
    // Right: Add new section at the top right, then the sections in no group (scrolled).
    LinearLayout rightSide = new LinearLayout(activity);
    rightSide.setOrientation(LinearLayout.VERTICAL);
    android.widget.Button addSection = button(SectionCollection.ADD_SECTION, "sc-add-section");
    addSection.setOnClickListener(v -> this.addSection());
    LinearLayout.LayoutParams top = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    top.gravity = android.view.Gravity.END;
    rightSide.addView(addSection, top);
    this.right = new LinearLayout(activity);
    this.right.setOrientation(LinearLayout.VERTICAL);
    ScrollView rs = new ScrollView(activity);
    rs.addView(this.right);
    rightSide.addView(rs, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
    root.addView(leftSide, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(1), LinearLayout.LayoutParams.MATCH_PARENT);
    lp.setMargins(dp(4), 0, dp(4), 0);
    root.addView(line, lp);
    root.addView(rightSide, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.4f));
    this.root = root;
    this.dialog = new AlertDialog.Builder(activity).setTitle(SectionCollection.TITLE + " · " + app).setView(root)
        .setPositiveButton(SectionCollection.CLOSE, null).create();
    this.dialog.setOnDismissListener(d -> {
      if (closed != null) closed.run();
    });
    this.refresh();
  }

  /** The view (groups left, sections right), for a window of another's: File > Program Section Collections. */
  LinearLayout root;

  /** The program's Section Collection as a view (its window not shown), for File > Program Section Collections. */
  static SectionCollectionScreen embedded(Activity activity, String app) {
    String saved = PyJavParams.load(activity, app + ".java");
    SectionCollectionScreen sc = new SectionCollectionScreen(activity, app, saved == null ? "" : SectionCollection.lorasIn(saved), null, null);
    last = sc;
    return sc;
  }

  /** Shows the program's Section Collection; `closed` runs when it closes (Browse sections listed again). */
  static SectionCollectionScreen show(Activity activity, String app, Runnable closed) {
    return show(activity, app, PyJavParams.load(activity, app + ".java") == null ? "" : SectionCollection.lorasIn(PyJavParams.load(activity, app + ".java")), null, closed);
  }

  static SectionCollectionScreen show(Activity activity, String app, String lorasNow, Runnable closed) {
    return show(activity, app, lorasNow, null, closed);
  }

  /** Shows it with the LoRAs the Params have now (Add new section's list has them first). */
  /** Shows it with the Params' LoRAs now and the program's rows (Add new section and Edit data have its other rows). */
  static SectionCollectionScreen show(Activity activity, String app, String lorasNow, List<ProgramParams.Param> ps, Runnable closed) {
    SectionCollectionScreen sc = new SectionCollectionScreen(activity, app, lorasNow, ps, closed);
    last = sc;
    sc.dialog.show();
    // Most of the screen: both sides have room for their lists.
    android.util.DisplayMetrics m = activity.getResources().getDisplayMetrics();
    if (sc.dialog.getWindow() != null) sc.dialog.getWindow().setLayout((int) (m.widthPixels * 0.98), (int) (m.heightPixels * 0.9));
    return sc;
  }

  int dp(int n) {
    return Math.round(n * this.activity.getResources().getDisplayMetrics().density);
  }

  android.widget.Button button(String text, String tag) {
    android.widget.Button b = new android.widget.Button(this.activity);
    b.setText(text);
    b.setTag(tag);
    b.setAllCaps(false);
    return b;
  }

  PromptVault vault() throws Exception {
    return PromptVault.open(this.activity.getFilesDir());
  }

  void say(String text) {
    android.widget.Toast.makeText(this.activity, text, android.widget.Toast.LENGTH_LONG).show();
  }

  /** The two-field dialog (group or section, Edit name); `done` gets the texts. */
  void ask(String title, String first, String firstNow, String second, String secondNow, boolean longSecond, String ok, String cancel,
      final java.util.function.BiConsumer<String, String> done) {
    LinearLayout box = new LinearLayout(this.activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(20), dp(8), dp(20), 0);
    final EditText a = new EditText(this.activity);
    a.setTag("sc-ask-first");
    a.setSingleLine(true);
    a.setHint(first);
    a.setText(firstNow);
    final EditText b = new EditText(this.activity);
    b.setTag("sc-ask-second");
    b.setHint(second);
    b.setText(secondNow);
    b.setMinLines(longSecond ? 4 : 2);
    b.setGravity(android.view.Gravity.TOP);
    TextView fl = new TextView(this.activity);
    fl.setText(first);
    TextView sl = new TextView(this.activity);
    sl.setText(second);
    box.addView(fl);
    box.addView(a);
    box.addView(sl);
    box.addView(b);
    lastAsk = new AlertDialog.Builder(this.activity).setTitle(title).setView(box)
        .setPositiveButton(ok, (d, w) -> done.accept(a.getText().toString(), b.getText().toString()))
        .setNegativeButton(cancel, null).show();
  }

  /** Import sections from folder: the system's folder picker; importPicked goes on with the folder. */
  void importFolder() {
    importing = this;
    android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT_TREE);
    intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
    this.activity.startActivityForResult(intent, IMPORT_DIR);
  }

  /** The folder picked: its .txt and .prompt files read (by name), then the group and the question. */
  static void importPicked(Activity activity, android.net.Uri tree) {
    SectionCollectionScreen sc = importing;
    importing = null;
    if (sc == null) return;
    java.util.TreeMap<String, String> docs = new java.util.TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
    android.database.Cursor c = null;
    try {
      c = activity.getContentResolver().query(android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, android.provider.DocumentsContract.getTreeDocumentId(tree)),
          new String[] {android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID, android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
      while (c != null && c.moveToNext()) if (SectionCollection.importable(c.getString(1))) docs.put(c.getString(1), c.getString(0));
    } catch (Exception ex) {
      sc.say("Could not read the folder: " + ex.getMessage());
      return;
    } finally {
      if (c != null) c.close();
    }
    java.util.Map<String, byte[]> files = new java.util.LinkedHashMap<String, byte[]>();
    for (java.util.Map.Entry<String, String> e : docs.entrySet()) {
      try (java.io.InputStream in = activity.getContentResolver().openInputStream(android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, e.getValue()))) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int n; in != null && (n = in.read(b)) > 0; ) out.write(b, 0, n);
        files.put(e.getKey(), out.toByteArray());
      } catch (Exception ignored) {
        // left out
      }
    }
    sc.importFrom(files, MediaDir.label(tree.toString()));
  }

  /** The files (name -> bytes) into the selected group, or the one asked for; asked first. */
  void importFrom(final java.util.Map<String, byte[]> files, final String folder) {
    if (files.isEmpty()) {
      importSaid = "No .txt or .prompt files in " + folder;
      this.say(importSaid);
      return;
    }
    final java.util.function.Consumer<String> ask = group -> {
      lastAsk = new AlertDialog.Builder(this.activity).setTitle(SectionCollection.IMPORT).setMessage(SectionCollection.importAsk(files.size(), folder, this.app, group))
          .setPositiveButton("Import", (d, w) -> {
            try {
              int[] r = SectionCollection.importAll(this.vault(), this.app, files, group);
              if (!SectionCollection.NO_GROUP_PICK.equals(group)) this.open.add(group.toLowerCase(java.util.Locale.ROOT));
              this.refresh();
              importSaid = SectionCollection.imported(r, group);
            } catch (Exception ex) {
              importSaid = "Could not import the sections: " + ex.getMessage();
            }
            this.say(importSaid);
          })
          .setNegativeButton("Cancel", null).show();
    };
    if (this.selected != null) {
      ask.accept(this.selected);
      return;
    }
    if (importGroup != null) {
      ask.accept(importGroup);
      return;
    }
    try {
      final List<String> picks = SectionCollection.groupPicks(this.vault(), this.app);
      lastMenu = new AlertDialog.Builder(this.activity).setTitle(SectionCollection.IMPORT_GROUP_ASK)
          .setItems(picks.toArray(new String[0]), (d, w) -> ask.accept(picks.get(w))).setNegativeButton("Cancel", null).show();
    } catch (Exception ex) {
      this.say("Could not read the groups: " + ex.getMessage());
    }
  }

  void confirm(String text, final Runnable yes) {
    lastAsk = new AlertDialog.Builder(this.activity).setTitle(SectionCollection.DELETE).setMessage(text)
        .setPositiveButton(SectionCollection.DELETE, (d, w) -> yes.run()).setNegativeButton("Cancel", null).show();
  }

  void addGroup() {
    this.ask(SectionCollection.ADD_GROUP, SectionCollection.GROUP_NAME, "", SectionCollection.DESCRIPTION, "", false, "OK", "Cancel", (name, note) -> {
      try {
        String bad = SectionCollection.addGroup(this.vault(), this.app, name, note);
        if (bad != null) this.say(bad);
      } catch (Exception ex) {
        this.say("Could not add the group: " + ex.getMessage());
      }
      this.refresh();
    });
  }

  /** The section form shown last (the tests). */
  static AlertDialog lastNew;

  /**
   * The section form (Add new section, Edit data, the Params' Save as new): name, description, prompt,
   * LoRAs (a list), group (a list) and the program's other rows; `done` gets the form as OK left it.
   */
  static void form(final Activity activity, String title, SectionCollection.Form init, final List<String> loras, final List<String> groups,
      List<ProgramParams.Param> extras, final java.util.function.Consumer<SectionCollection.Form> done) {
    final float dpx = activity.getResources().getDisplayMetrics().density;
    LinearLayout box = new LinearLayout(activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(Math.round(20 * dpx), Math.round(8 * dpx), Math.round(20 * dpx), 0);
    final EditText name = field(activity, box, SectionCollection.SECTION_NAME, "sc-new-name", 1, init.name);
    final EditText note = field(activity, box, SectionCollection.DESCRIPTION, "sc-new-note", 2, init.note);
    final EditText prompt = field(activity, box, SectionCollection.PROMPT, "sc-new-prompt", 4, init.prompt);
    final android.widget.Spinner lp = pick(activity, box, SectionCollection.LORAS, "sc-new-loras", loras, init.loras);
    final android.widget.Spinner gp = pick(activity, box, SectionCollection.GROUP, "sc-new-group", groups, init.group);
    // The program's other rows (and any other entry the section has): a field each.
    final java.util.LinkedHashMap<String, EditText> other = new java.util.LinkedHashMap<String, EditText>();
    java.util.LinkedHashMap<String, String> labels = new java.util.LinkedHashMap<String, String>();
    for (ProgramParams.Param x : SectionCollection.extraRows(extras)) labels.put(x.token, SectionCollection.rowLabel(x));
    for (java.util.Map.Entry<String, String> e : labels.entrySet())
      other.put(e.getKey(), field(activity, box, e.getValue(), "sc-new-row:" + e.getKey(), 1, init.extra.containsKey(e.getKey()) ? init.extra.get(e.getKey()) : ""));
    ScrollView sv = new ScrollView(activity);
    sv.addView(box);
    boolean edit = SectionCollection.EDIT_NAME.equals(title);
    final java.util.function.Function<Boolean, SectionCollection.Form> read = asNew -> {
      SectionCollection.Form f = new SectionCollection.Form();
      f.asNew = asNew;
      f.name = name.getText().toString();
      f.note = note.getText().toString();
      f.prompt = prompt.getText().toString();
      f.loras = loras.get(Math.max(0, lp.getSelectedItemPosition()));
      f.group = groups.get(Math.max(0, gp.getSelectedItemPosition()));
      f.extra.putAll(init.extra);
      for (java.util.Map.Entry<String, EditText> e : other.entrySet()) f.extra.put(e.getKey(), e.getValue().getText().toString());
      return f;
    };
    AlertDialog.Builder b = new AlertDialog.Builder(activity).setTitle(title).setView(sv);
    // Edit data: Save as too (a new section, the one edited kept).
    if (edit) b.setNeutralButton(SectionCollection.SAVE_AS, (d, w) -> done.accept(read.apply(true)));
    lastNew = b
        .setPositiveButton(edit ? SectionCollection.SAVE : "OK", (d, w) -> {
          SectionCollection.Form f = new SectionCollection.Form();
          f.name = name.getText().toString();
          f.note = note.getText().toString();
          f.prompt = prompt.getText().toString();
          f.loras = loras.get(Math.max(0, lp.getSelectedItemPosition()));
          f.group = groups.get(Math.max(0, gp.getSelectedItemPosition()));
          f.extra.putAll(init.extra);
      for (java.util.Map.Entry<String, EditText> e : other.entrySet()) f.extra.put(e.getKey(), e.getValue().getText().toString());
          done.accept(f);
        })
        .setNegativeButton(edit ? SectionCollection.EXIT : "Cancel", null).show();
  }

  /** Add new section: the form, empty (the Params' LoRAs listed first). */
  void addSection() {
    addSection(null);
  }

  /** Add new section, its group picked already (a group's menu: that group; null: none). */
  void addSection(String group) {
    final SectionCollection.Form init = new SectionCollection.Form();
    if (group != null) init.group = group;
    // Its LoRA and group lists read off the screen's thread (a big table's thousands of sections held it: Android closed Pulsekit).
    Thread t = new Thread(() -> {
      List<String> loras, groups;
      try {
        loras = SectionCollection.recentLoras(this.vault(), this.app, this.lorasNow);
        groups = SectionCollection.groupPicks(this.vault(), this.app);
      } catch (Exception ex) {
        this.activity.runOnUiThread(() -> this.say("Could not read the sections: " + ex.getMessage()));
        return;
      }
      this.activity.runOnUiThread(() -> {
        if (this.activity.isFinishing()) return;
        form(this.activity, SectionCollection.ADD_SECTION, init, loras, groups, this.extras, f -> {
          // Saved off the screen's thread (the database written held the screen 2.5 s), the list shown again after.
          Thread save = new Thread(() -> {
            String bad;
            try {
              bad = SectionCollection.add(this.vault(), this.app, f);
            } catch (Exception ex) {
              bad = "Could not add the section: " + ex.getMessage();
            }
            final String said = bad;
            this.activity.runOnUiThread(() -> {
              if (said != null) this.say(said);
              if (!this.activity.isFinishing()) this.refresh();
            });
          }, "pulsekit-section-add");
          save.setDaemon(true);
          save.start();
          lastAdd = save;
        });
      });
    }, "pulsekit-add-section");
    t.setDaemon(true);
    t.start();
    lastFormRead = t;
  }

  /** The last Add's save (the tests wait for it). */
  static volatile Thread lastAdd;

  /** The last form's lists being read (the tests wait for it). */
  static volatile Thread lastFormRead;

  /** Edit data: the section's form, every field (its rows too). */
  void editData(final PromptVault.SogniSection s) {
    final SectionCollection.Form init = SectionCollection.formOf(s);
    Thread t = new Thread(() -> {
      List<String> loras, groups;
      try {
        loras = SectionCollection.lorasFor(this.vault(), this.app, this.lorasNow, init);
        groups = SectionCollection.groupPicks(this.vault(), this.app);
      } catch (Exception ex) {
        this.activity.runOnUiThread(() -> this.say("Could not read the sections: " + ex.getMessage()));
        return;
      }
      this.activity.runOnUiThread(() -> {
        if (this.activity.isFinishing()) return;
        form(this.activity, SectionCollection.EDIT_NAME, init, loras, groups, this.extras, f -> {
          try {
            String bad = f.asNew ? SectionCollection.saveAs(this.vault(), s, f) : SectionCollection.update(this.vault(), s, f);
            if (bad != null) this.say(bad);
          } catch (Exception ex) {
            this.say("Could not save the section: " + ex.getMessage());
          }
          this.refresh();
        });
      });
    }, "pulsekit-edit-section");
    t.setDaemon(true);
    t.start();
    lastFormRead = t;
  }

  static EditText field(Activity activity, LinearLayout box, String label, String tag, int lines, String now) {
    TextView l = new TextView(activity);
    l.setText(label);
    box.addView(l);
    EditText e = new EditText(activity);
    e.setTag(tag);
    if (lines == 1) e.setSingleLine(true);
    else {
      e.setMinLines(lines);
      e.setGravity(android.view.Gravity.TOP);
    }
    e.setText(now == null ? "" : now);
    box.addView(e);
    return e;
  }

  static android.widget.Spinner pick(Activity activity, LinearLayout box, String label, String tag, List<String> items, String now) {
    TextView l = new TextView(activity);
    l.setText(label);
    l.setPadding(0, Math.round(6 * activity.getResources().getDisplayMetrics().density), 0, 0);
    box.addView(l);
    android.widget.Spinner sp = new android.widget.Spinner(activity);
    sp.setTag(tag);
    android.widget.ArrayAdapter<String> a = new android.widget.ArrayAdapter<String>(activity, android.R.layout.simple_spinner_item, items);
    a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    sp.setAdapter(a);
    sp.setSelection(Math.max(0, items.indexOf(now)));
    box.addView(sp);
    return sp;
  }


  /** Both sides drawn again from the library. */
  @SuppressWarnings("unchecked")
  void refresh() {
    this.left.removeAllViews();
    this.right.removeAllViews();
    List<SectionCollection.Group> groups;
    List<PromptVault.SogniSection> loose;
    try {
      groups = SectionCollection.groups(this.vault(), this.app);
      loose = SectionCollection.loose(this.vault(), this.app);
    } catch (Exception ex) {
      TextView t = new TextView(this.activity);
      t.setText("Could not read the sections: " + ex.getMessage());
      this.left.addView(t);
      return;
    }
    // A search: the groups and sections found, the groups found by their sections open. (Many sections: looked through
    // off the screen's thread, "Searching..." meanwhile; searching them on it held the screen until Android closed Pulsekit.)
    this.searchOpen.clear();
    if (!this.searchTerm.isEmpty()) {
      final int in = SectionCollection.searchIn;
      final String key = SectionCollection.searchKey(this.app, this.searchTerm);
      int all = in == SectionCollection.IN_GROUPS ? groups.size() : loose.size();
      if (in != SectionCollection.IN_GROUPS) for (SectionCollection.Group g : groups) all += g.sections.size();
      Object[] had = this.searched;
      PromptVault sv;
      try {
        sv = this.vault();
      } catch (Exception ex) {
        sv = null;
      }
      // (The term and the sections as they were: the last search's results again, nothing searched.)
      Object[] kept = SectionCollection.lastSearch;
      if (sv != null && kept != null && key.equals(kept[0]) && kept[1] == sv && ((Integer) kept[2]).intValue() == sv.edits) {
        groups = (List<SectionCollection.Group>) kept[3];
        loose = (List<PromptVault.SogniSection>) kept[4];
        this.searchOpen.addAll((java.util.Set<String>) kept[5]);
      } else if (had != null && key.equals(had[0]) && ((Integer) had[1]).intValue() == this.searchGen) {
        groups = (List<SectionCollection.Group>) had[2];
        loose = (List<PromptVault.SogniSection>) had[3];
        this.searchOpen.addAll((java.util.Set<String>) had[4]);
        if (sv != null) SectionCollection.lastSearch = new Object[] {had[0], sv, had[5], groups, loose, had[4]};
        this.searched = null;
      } else if (all > SEARCH_OFF_SCREEN) {
        final String term = this.searchTerm;
        final Integer gen = Integer.valueOf(++this.searchGen);
        final List<SectionCollection.Group> g0 = groups;
        final List<PromptVault.SogniSection> l0 = loose;
        final Integer stamp = Integer.valueOf(sv == null ? -1 : sv.edits);
        TextView wait = note("Searching \"" + term + "\" in " + all + " sections\u2026");
        wait.setTag("sc-search-wait");
        this.left.addView(wait);
        new Thread(() -> {
          java.util.Set<String> open = new java.util.HashSet<String>();
          List<SectionCollection.Group> g1 = SectionCollection.search(g0, term, open, in);
          List<PromptVault.SogniSection> l1 = SectionCollection.search(l0, term, in);
          this.activity.runOnUiThread(() -> {
            if (!term.equals(this.searchTerm) || in != SectionCollection.searchIn || gen.intValue() != this.searchGen) return;
            this.searched = new Object[] {key, gen, g1, l1, open, stamp};
            this.refresh();
          });
        }, "pulsekit-section-search").start();
        return;
      } else {
        groups = SectionCollection.search(groups, this.searchTerm, this.searchOpen, in);
        loose = SectionCollection.search(loose, this.searchTerm, in);
        if (sv != null) SectionCollection.lastSearch = new Object[] {key, sv, Integer.valueOf(sv.edits), groups, loose, new java.util.HashSet<String>(this.searchOpen)};
      }
      int secs = 0;
      for (SectionCollection.Group g : groups) secs += g.sections.size();
      TextView found = note(SectionCollection.searchSaid(this.searchTerm, groups.size(), secs, loose.size()) + " (🔍 with nothing typed: all)");
      found.setTag("sc-search-said");
      this.left.addView(found);
    }
    if (groups.isEmpty()) this.left.addView(note(this.searchTerm.isEmpty() ? SectionCollection.NO_GROUPS : "No group found"));
    for (SectionCollection.Group g : groups) this.left.addView(this.groupRow(g));
    if (loose.isEmpty()) this.right.addView(note(SectionCollection.NO_SECTIONS));
    // (A page at a time: thousands of text boxes at once kept the screen busy until Android closed Pulsekit.)
    int shown = Math.min(loose.size(), this.looseShown);
    for (int k = 0; k < shown; k++) this.right.addView(this.sectionBox(loose.get(k)));
    if (loose.size() > shown) {
      android.widget.Button more = button("Show " + Math.min(LOOSE_PAGE, loose.size() - shown) + " more (" + (loose.size() - shown) + " left)", "sc-loose-more");
      more.setOnClickListener(v -> {
        this.looseShown += LOOSE_PAGE;
        this.refresh();
      });
      this.right.addView(more);
    }
  }

  /** How many sections an open group shows, and the loose ones, a page at a time (more with Show more). */
  static final int GROUP_PAGE = 100, LOOSE_PAGE = 50;
  /** The search typed ("" none), and the groups it found by their sections (shown open; their + shuts them). */
  String searchTerm = "";
  final java.util.Set<String> searchOpen = new java.util.HashSet<String>();
  final java.util.Map<String, Integer> groupShown = new java.util.HashMap<String, Integer>();
  int looseShown = LOOSE_PAGE;
  /** More sections than this: searched off the screen's thread. */
  static int SEARCH_OFF_SCREEN = 3000;
  /** The search made off the screen's thread, for the refresh it asked for: {term, its number, groups, loose, groups open}. */
  Object[] searched;
  int searchGen;

  TextView note(String text) {
    TextView t = new TextView(this.activity);
    t.setText(text);
    t.setPadding(dp(4), dp(8), dp(4), dp(8));
    return t;
  }

  View groupRow(final SectionCollection.Group g) {
    LinearLayout row = new LinearLayout(this.activity);
    row.setOrientation(LinearLayout.VERTICAL);
    row.setTag("sc-group:" + g.name);
    row.setPadding(0, dp(2), 0, dp(6));
    LinearLayout head = new LinearLayout(this.activity);
    head.setOrientation(LinearLayout.HORIZONTAL);
    head.setGravity(android.view.Gravity.CENTER_VERTICAL);
    TextView name = new TextView(this.activity);
    name.setTag("sc-group-name:" + g.name);
    final boolean picked = g.name.equalsIgnoreCase(this.selected);
    name.setText((picked ? "\u25b8 " : "") + SectionCollection.groupLabel(g));
    if (picked) name.setBackgroundColor(0x553D7BFD);
    // A tap on the name selects the group (again: none); Import sections from folder puts its sections there.
    name.setOnClickListener(v -> {
      this.selected = picked ? null : g.name;
      this.refresh();
    });
    name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16);
    name.setPadding(dp(4), dp(8), dp(4), dp(8));
    head.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    // ⋮: the group's menu (as a long press on its name).
    android.widget.Button more = this.small("\u22ee", "sc-group-menu:" + g.name);
    more.setOnClickListener(v -> this.groupMenu(v, g));
    head.addView(more);
    final boolean isOpen = this.open.contains(g.name.toLowerCase(java.util.Locale.ROOT)) != this.searchOpen.contains(g.name.toLowerCase(java.util.Locale.ROOT));
    if (!g.sections.isEmpty()) {
      android.widget.Button plus = button(isOpen ? SectionCollection.SHUT : SectionCollection.OPEN, "sc-open:" + g.name);
      plus.setOnClickListener(v -> {
        String k = g.name.toLowerCase(java.util.Locale.ROOT);
        if (!this.open.remove(k)) this.open.add(k);
        this.refresh();
      });
      head.addView(plus, new LinearLayout.LayoutParams(dp(40), dp(40)));
    }
    row.addView(head);
    if (!g.note.isEmpty()) {
      TextView n = new TextView(this.activity);
      n.setText(g.note);
      n.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.ITALIC);
      n.setPadding(dp(8), 0, dp(4), dp(2));
      row.addView(n);
    }
    name.setOnLongClickListener(v -> {
      this.groupMenu(v, g);
      return true;
    });
    // A section dropped on the group (its row, its name or one of its sections) goes into it.
    View.OnDragListener drop = (v, e) -> {
      if (e.getAction() == android.view.DragEvent.ACTION_DRAG_STARTED) return true;
      if (e.getAction() == android.view.DragEvent.ACTION_DRAG_ENTERED) v.setBackgroundColor(0x3300AAFF);
      if (e.getAction() == android.view.DragEvent.ACTION_DRAG_EXITED || e.getAction() == android.view.DragEvent.ACTION_DRAG_ENDED) v.setBackgroundColor(0);
      if (e.getAction() == android.view.DragEvent.ACTION_DROP && e.getClipData() != null && e.getClipData().getItemCount() > 0) {
        v.setBackgroundColor(0);
        this.dropOn(g.name, String.valueOf(e.getClipData().getItemAt(0).getText()));
      }
      return true;
    };
    row.setOnDragListener(drop);
    if (isOpen) {
      final String gk = g.name.toLowerCase(java.util.Locale.ROOT);
      int limit = this.groupShown.containsKey(gk) ? this.groupShown.get(gk) : GROUP_PAGE;
      int count = 0;
      for (final PromptVault.SogniSection s : g.sections) {
        if (count++ >= limit) break;
        // Its ⋮ on a row above it, the text the row's whole width.
        LinearLayout one = new LinearLayout(this.activity);
        one.setOrientation(LinearLayout.VERTICAL);
        one.setPadding(dp(10), 0, 0, dp(4));
        TextView label = new TextView(this.activity);
        label.setTag("sc-in:" + s.id);
        label.setText(SectionCollection.shortLabel(s));
        label.setPadding(dp(4), dp(6), dp(4), dp(6));
        label.setOnLongClickListener(v -> {
          this.sectionMenu(v, s, null);
          return true;
        });
        // A tap: the section shown fully (its row may be cut short).
        label.setOnClickListener(v -> this.showFull(s, g.sections));
        android.widget.Button more2 = this.small("\u22ee", "sc-section-menu:" + s.id);
        more2.setOnClickListener(v -> this.sectionMenu(v, s, null));
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(32));
        up.gravity = android.view.Gravity.END;
        one.addView(more2, up);
        one.addView(label, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        row.addView(one);
      }
      if (g.sections.size() > limit) {
        final int now = limit;
        android.widget.Button showMore = button("Show " + Math.min(GROUP_PAGE, g.sections.size() - limit) + " more (" + (g.sections.size() - limit) + " left)", "sc-group-more:" + g.name);
        showMore.setOnClickListener(v -> {
          this.groupShown.put(gk, now + GROUP_PAGE);
          this.refresh();
        });
        row.addView(showMore);
      }
    }
    return row;
  }

  View sectionBox(final PromptVault.SogniSection s) {
    LinearLayout box = new LinearLayout(this.activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setTag("sc-section:" + s.id);
    box.setPadding(dp(2), dp(4), dp(2), dp(8));
    LinearLayout head = new LinearLayout(this.activity);
    head.setOrientation(LinearLayout.HORIZONTAL);
    head.setGravity(android.view.Gravity.CENTER_VERTICAL);
    TextView name = new TextView(this.activity);
    name.setTag("sc-head:" + s.id);
    name.setText(SectionCollection.heading(s));
    name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    head.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    final EditText text = new EditText(this.activity);
    // ⋮: the section's menu (as a long press on its text).
    android.widget.Button more = this.small("\u22ee", "sc-section-menu:" + s.id);
    more.setOnClickListener(v -> this.sectionMenu(v, s, text));
    head.addView(more);
    text.setTag("sc-text:" + s.id);
    text.setText(s.text == null ? "" : s.text.trim());
    text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
    text.setGravity(android.view.Gravity.TOP);
    text.setMinLines(2);
    // Held: the section's menu (the text box's own copy and paste are in it too: Save keeps changes).
    text.setOnLongClickListener(v -> {
      this.sectionMenu(v, s, text);
      return true;
    });
    name.setOnLongClickListener(v -> {
      this.sectionMenu(v, s, text);
      return true;
    });
    box.addView(head);
    box.addView(text);
    return box;
  }

  /** A section dropped on a group: the drag's text read and the section moved. */
  void dropOn(String group, String dragText) {
    long id = SectionCollection.dragged(dragText);
    if (id < 0) return;
    try {
      SectionCollection.move(this.vault(), id, group);
    } catch (Exception ex) {
      this.say("Could not move the section: " + ex.getMessage());
    }
    this.refresh();
  }

  void moveTo(PromptVault.SogniSection s, String group) {
    this.dropOn(group, SectionCollection.dragText(s));
  }

  /** A small button (⋮) for a row's menu. */
  android.widget.Button small(String text, String tag) {
    android.widget.Button b = new android.widget.Button(this.activity, null, android.R.attr.buttonStyleSmall);
    b.setText(text);
    b.setTag(tag);
    b.setAllCaps(false);
    b.setMinWidth(0);
    b.setMinimumWidth(0);
    b.setPadding(dp(8), 0, dp(8), 0);
    return b;
  }

  /** A section shown fully (its name, description, when it was saved, its entries). */
  void showFull(PromptVault.SogniSection s) {
    this.showFull(s, null);
  }

  /** The sections ◀ ▶ go through (the group's shown), and where the full view is in them. */
  List<PromptVault.SogniSection> fullList;

  /** A section shown fully, ◀ ▶ to the one before and after it in `list` (null: none). */
  void showFull(final PromptVault.SogniSection s, final List<PromptVault.SogniSection> list) {
    this.fullList = list == null ? null : new java.util.ArrayList<PromptVault.SogniSection>(list);
    final TextView t = new TextView(this.activity);
    t.setTag("sc-full-text");
    t.setText(SogniSections.full(s));
    t.setTextIsSelectable(true);
    t.setPadding(dp(20), dp(8), dp(20), 0);
    ScrollView sv = new ScrollView(this.activity);
    sv.addView(t);
    // Its move buttons under the text: into another group, or into SogniChat's Action or Background table.
    LinearLayout box = new LinearLayout(this.activity);
    box.setOrientation(LinearLayout.VERTICAL);
    box.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
    LinearLayout row = new LinearLayout(this.activity);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setPadding(dp(12), dp(6), dp(12), 0);
    android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this.activity);
    hs.addView(row);
    box.addView(hs, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    final AlertDialog[] shown = new AlertDialog[1];
    // ◀ n/N ▶: the group's section before or after this one.
    final List<PromptVault.SogniSection> around = this.fullList;
    final int at = around == null ? -1 : indexOf(around, s);
    if (at >= 0 && around.size() > 1) {
      // ⏮ ◀ n/N ▶ ⏭: the first, the one before, the one after, the last.
      for (final int step : new int[] {-2, -1, 1, 2}) {
        final int to = step == -2 ? 0 : step == 2 ? around.size() - 1 : at + step;
        String[] tags = {"sc-full-first", "sc-full-prev", "", "sc-full-next", "sc-full-last"};
        String[] marks = {"\u23ee", "\u25c0", "", "\u25b6", "\u23ed"};
        android.widget.Button nb = this.small(marks[step + 2], tags[step + 2]);
        nb.setEnabled(to >= 0 && to < around.size() && to != at);
        nb.setOnClickListener(v -> {
          if (shown[0] != null) shown[0].dismiss();
          this.showFull(around.get(to), around);
        });
        row.addView(nb);
        if (step == -1) {
          TextView pos = new TextView(this.activity);
          pos.setTag("sc-full-pos");
          pos.setText((at + 1) + "/" + around.size());
          pos.setPadding(dp(6), 0, dp(6), 0);
          pos.setGravity(android.view.Gravity.CENTER_VERTICAL);
          row.addView(pos, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        }
      }
    }
    // (After a Delete: the next one shown, as after a move.)
    final Runnable next = () -> {
      if (at >= 0 && around.size() > 1) {
        List<PromptVault.SogniSection> rest = new java.util.ArrayList<PromptVault.SogniSection>(around);
        rest.remove(at);
        this.showFull(rest.get(Math.min(at, rest.size() - 1)), rest);
      }
    };
    // (The page's own targets: a program's to Actions and Backgrounds, the Action table's to Avatar and Backgrounds, the Background table's to Avatar and Actions.)
    final int[] tg = SectionCollection.targets(this.app);
    // (Two rows under the arrows: Edit, Keep selected, Delete; then the moves. One long row hid Edit off the screen's edge.)
    String[][] bs = {{SectionCollection.FULL_EDIT, "sc-full-edit"}, {SectionCollection.FULL_KEEP, "sc-full-keep"}, {SectionCollection.FULL_DELETE, "sc-full-delete"},
        {SectionCollection.FULL_MOVE, "sc-full-move"}, {SectionCollection.fullLabel(tg[0]), "sc-full-" + SectionCollection.tagOf(tg[0])}, {SectionCollection.fullLabel(tg[1]), "sc-full-" + SectionCollection.tagOf(tg[1])}};
    LinearLayout[] rows = new LinearLayout[2];
    for (int r = 0; r < 2; r++) {
      rows[r] = new LinearLayout(this.activity);
      rows[r].setOrientation(LinearLayout.HORIZONTAL);
      rows[r].setPadding(dp(12), dp(2), dp(12), 0);
      android.widget.HorizontalScrollView rs = new android.widget.HorizontalScrollView(this.activity);
      rs.addView(rows[r]);
      box.addView(rs, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }
    int bi = 0;
    for (final String[] b : bs) {
      final LinearLayout into = rows[bi++ < 3 ? 0 : 1];
      android.widget.Button mb = this.small(b[0], b[1]);
      mb.setOnClickListener(v -> {
        if (b[1].equals("sc-full-edit")) {
          if (shown[0] != null) shown[0].dismiss();
          this.editPrompt(s, () -> this.showFull(s, around));
          return;
        }
        if (b[1].equals("sc-full-keep")) {
          // Keep selected: only the text selected stays (the rest of the prompt cut); shown again.
          int a0 = Math.max(0, Math.min(t.getSelectionStart(), t.getSelectionEnd())), a1 = Math.max(t.getSelectionStart(), t.getSelectionEnd());
          String sel = a1 > a0 ? t.getText().toString().substring(a0, a1) : "";
          try {
            lastSaid = SectionCollection.keepSelected(this.vault(), s, sel);
          } catch (Exception ex) {
            lastSaid = "Could not keep it: " + ex.getMessage();
          }
          this.say(lastSaid);
          if (!sel.trim().isEmpty()) {
            if (shown[0] != null) shown[0].dismiss();
            this.refresh();
            this.showFull(s, around);
          }
          return;
        }
        if (shown[0] != null) shown[0].dismiss();
        if (b[1].equals("sc-full-delete")) {
          this.confirm(SectionCollection.deleteAsk(s), () -> {
            try {
              this.vault().deleteSogniSection(s.id);
              lastSaid = "Deleted";
            } catch (Exception ex) {
              lastSaid = "Could not delete the section: " + ex.getMessage();
            }
            this.refresh();
            next.run();
          });
          return;
        }
        if (b[1].equals("sc-full-move")) this.moveMenu(s);
        else {
          // (Moved: the next one shown, going through a group one by one; the group's question cancelled: this one again.)
          this.toPart(s, b[1].equals("sc-full-" + SectionCollection.tagOf(tg[0])) ? tg[0] : tg[1], () -> {
            if (at >= 0 && around.size() > 1) {
              List<PromptVault.SogniSection> rest = new java.util.ArrayList<PromptVault.SogniSection>(around);
              rest.remove(at);
              this.showFull(rest.get(Math.min(at, rest.size() - 1)), rest);
            }
          }, () -> this.showFull(s, around));
        }
      });
      into.addView(mb);
    }
    if (row.getChildCount() == 0) box.removeView(hs);
    lastFull = shown[0] = new AlertDialog.Builder(this.activity).setTitle(SogniSections.label(s)).setView(box).setPositiveButton(SectionCollection.CLOSE, null).show();
  }

  /** Edit: the section's prompt in a box of its own; Save keeps it; `then` after Save or Cancel (null: nothing). */
  void editPrompt(final PromptVault.SogniSection s, final Runnable then) {
    final EditText area = new EditText(this.activity);
    area.setTag("sc-edit-text");
    area.setText(SectionCollection.formOf(s).prompt);
    area.setMinLines(6);
    area.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
    lastEdit = new AlertDialog.Builder(this.activity).setTitle(SectionCollection.FULL_EDIT + ": " + SogniSections.label(s)).setView(area)
        .setPositiveButton(SectionCollection.SAVE, (d, w) -> {
          try {
            lastSaid = SectionCollection.savePrompt(this.vault(), s, area.getText().toString());
          } catch (Exception ex) {
            lastSaid = "Could not save: " + ex.getMessage();
          }
          this.say(lastSaid);
          this.refresh();
          if (then != null) then.run();
        })
        .setNegativeButton("Cancel", (d, w) -> {
          if (then != null) then.run();
        }).show();
  }

  static int indexOf(List<PromptVault.SogniSection> list, PromptVault.SogniSection s) {
    for (int i = 0; i < list.size(); i++) if (list.get(i).id == s.id) return i;
    return -1;
  }

  /** Move to Actions / Backgrounds: the section's text into SogniChat's table, the section deleted. */
  void toPart(PromptVault.SogniSection s, int kind) {
    this.toPart(s, kind, null, null);
  }

  /** As above, the table's group asked first (by the word lists, none, or one of its groups); `after` once moved, `cancelled` when not. */
  void toPart(final PromptVault.SogniSection s, final int kind, final Runnable after, final Runnable cancelled) {
    this.askPartGroup(kind, 1, g -> {
      try {
        lastSaid = SectionCollection.moveTo(this.vault(), s, kind, g);
      } catch (Exception ex) {
        lastSaid = "Could not move: " + ex.getMessage();
      }
      this.say(lastSaid);
      this.refresh();
      if (after != null) after.run();
    }, cancelled);
  }

  /** A group's Search: its own search, the texts found listed (a tap shows one fully, ◀ ▶ through those found). */
  static AlertDialog lastGroupSearch;

  /** The group's Search: the texts found, each with its box; what is ticked (by id) and the texts found last (the tests). */
  final java.util.Set<Long> ticked = new java.util.LinkedHashSet<Long>();
  List<PromptVault.SogniSection> groupHits = new java.util.ArrayList<PromptVault.SogniSection>();

  void groupSearch(final String group) {
    this.ticked.clear();
    LinearLayout col = new LinearLayout(this.activity);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(16), dp(8), dp(16), 0);
    LinearLayout find = new LinearLayout(this.activity);
    find.setOrientation(LinearLayout.HORIZONTAL);
    final android.widget.AutoCompleteTextView term = this.termField("sc-gs-term");
    find.addView(term, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    final android.widget.Button go = button("\uD83D\uDD0D", "sc-gs-go");
    find.addView(go);
    col.addView(find);
    // The ticked ones: all found ticked (or none), → Actions, → Backgrounds, into one of the program's groups.
    LinearLayout acts = new LinearLayout(this.activity);
    acts.setOrientation(LinearLayout.HORIZONTAL);
    android.widget.HorizontalScrollView ah = new android.widget.HorizontalScrollView(this.activity);
    ah.addView(acts);
    col.addView(ah);
    // (The moves on a row of their own: one row hid Move into group off the window's edge.)
    LinearLayout moves = new LinearLayout(this.activity);
    moves.setOrientation(LinearLayout.HORIZONTAL);
    android.widget.HorizontalScrollView mh = new android.widget.HorizontalScrollView(this.activity);
    mh.addView(moves);
    col.addView(mh);
    final TextView said = note("");
    said.setTag("sc-gs-said");
    col.addView(said);
    final LinearLayout found = new LinearLayout(this.activity);
    found.setOrientation(LinearLayout.VERTICAL);
    ScrollView sv = new ScrollView(this.activity);
    sv.addView(found);
    col.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
    final Runnable[] run = new Runnable[1];
    run[0] = () -> {
      String t = term.getText().toString().trim();
      this.remember(term, t);
      found.removeAllViews();
      List<PromptVault.SogniSection> all;
      try {
        all = SectionCollection.inGroup(this.vault(), this.app, group);
      } catch (Exception ex) {
        said.setText("Could not read the sections: " + ex.getMessage());
        return;
      }
      final List<PromptVault.SogniSection> hits = SectionCollection.search(all, t);
      this.groupHits = hits;
      java.util.Set<Long> ids = new java.util.HashSet<Long>();
      for (PromptVault.SogniSection x : hits) ids.add(x.id);
      this.ticked.retainAll(ids);
      said.setText(hits.size() + " of " + all.size() + " in " + group + (t.isEmpty() ? "" : " with \"" + t + "\"") + (hits.size() > 200 ? " (the first 200 shown)" : "")
          + (this.ticked.isEmpty() ? "" : "; " + this.ticked.size() + " ticked"));
      for (int k = 0; k < hits.size() && k < 200; k++) {
        final PromptVault.SogniSection x = hits.get(k);
        LinearLayout row = new LinearLayout(this.activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.CheckBox box = new android.widget.CheckBox(this.activity);
        box.setTag("sc-gs-tick:" + x.id);
        box.setChecked(this.ticked.contains(x.id));
        box.setOnCheckedChangeListener((b, on) -> {
          if (on) this.ticked.add(x.id);
          else this.ticked.remove(x.id);
        });
        row.addView(box);
        TextView label = new TextView(this.activity);
        label.setTag("sc-gs-in:" + x.id);
        label.setText(SectionCollection.shortLabel(x));
        label.setPadding(dp(4), dp(8), dp(4), dp(8));
        label.setOnClickListener(w -> this.showFull(x, hits));
        row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        found.addView(row);
      }
    };
    go.setOnClickListener(v -> run[0].run());
    term.setOnEditorActionListener((v, id, ev) -> {
      go.performClick();
      return true;
    });
    android.widget.Button all = this.small("Tick all", "sc-gs-all");
    all.setOnClickListener(v -> {
      boolean every = !this.groupHits.isEmpty() && this.ticked.size() == this.groupHits.size();
      this.ticked.clear();
      if (!every) for (PromptVault.SogniSection x : this.groupHits) this.ticked.add(x.id);
      run[0].run();
    });
    acts.addView(all);
    // Delete selected: the ticked texts deleted (asked first).
    android.widget.Button del = this.small(SectionCollection.DELETE_SELECTED, "sc-gs-delete");
    del.setOnClickListener(v -> {
      final List<PromptVault.SogniSection> picked = new java.util.ArrayList<PromptVault.SogniSection>();
      for (PromptVault.SogniSection x : this.groupHits) if (this.ticked.contains(x.id)) picked.add(x);
      if (picked.isEmpty()) {
        this.say(lastSaid = "Tick the texts to delete first");
        return;
      }
      this.confirm(SectionCollection.deleteSelectedAsk(picked.size(), group), () -> this.inBackground("Deleting " + picked.size() + "\u2026", () -> {
        int gone = deleteAll(this.vault(), picked);
        return gone + (gone == 1 ? " entry" : " entries") + " deleted from " + group;
      }, run[0]));
    });
    acts.addView(del);
    final int[] tg = SectionCollection.targets(this.app);
    String[][] bs = {{SectionCollection.fullLabel(tg[0]), "sc-gs-" + SectionCollection.tagOf(tg[0])}, {SectionCollection.fullLabel(tg[1]), "sc-gs-" + SectionCollection.tagOf(tg[1])}, {SectionCollection.FULL_MOVE, "sc-gs-move"}};
    for (final String[] b : bs) {
      android.widget.Button mb = this.small(b[0], b[1]);
      mb.setOnClickListener(v -> {
        final List<PromptVault.SogniSection> picked = new java.util.ArrayList<PromptVault.SogniSection>();
        for (PromptVault.SogniSection x : this.groupHits) if (this.ticked.contains(x.id)) picked.add(x);
        if (picked.isEmpty()) {
          this.say(lastSaid = "Tick the texts to move first");
          return;
        }
        if (b[1].equals("sc-gs-move")) this.moveAllMenu(picked, run[0]);
        else {
          final int kind = b[1].equals("sc-gs-" + SectionCollection.tagOf(tg[0])) ? tg[0] : tg[1];
          this.askPartGroup(kind, picked.size(), g -> this.inBackground("Moving " + picked.size() + "\u2026", () -> SectionCollection.moveAllTo(this.vault(), picked, kind, g), run[0]), null);
        }
      });
      moves.addView(mb);
    }
    lastGroupSearch = new AlertDialog.Builder(this.activity).setTitle(SectionCollection.GROUP_SEARCH + ": " + group).setView(col).setPositiveButton(SectionCollection.CLOSE, null).show();
    android.util.DisplayMetrics m = this.activity.getResources().getDisplayMetrics();
    if (lastGroupSearch.getWindow() != null) lastGroupSearch.getWindow().setLayout((int) (m.widthPixels * 0.95), (int) (m.heightPixels * 0.85));
  }

  /** The table's group asked (by the word lists, none, or one of its groups): `picked` gets it (null: none). */
  void askPartGroup(final int kind, int count, final java.util.function.Consumer<String> picked, final Runnable cancelled) {
    final PromptVault v;
    try {
      v = this.vault();
    } catch (Exception ex) {
      this.say(lastSaid = "Could not move: " + ex.getMessage());
      return;
    }
    List<String> items = new java.util.ArrayList<String>();
    List<Runnable> does = new java.util.ArrayList<Runnable>();
    List<String> groups = new java.util.ArrayList<String>();
    groups.add(SectionCollection.TO_AUTO);
    groups.add(SectionCollection.TO_NO_GROUP);
    groups.addAll(SectionCollection.targetGroups(v, kind));
    for (final String g : groups) {
      items.add(g);
      does.add(() -> picked.accept(SectionCollection.TO_NO_GROUP.equals(g) ? null : g));
    }
    AlertDialog m = this.menu(SectionCollection.toLabel(kind) + (count > 1 ? " (" + count + ")" : "") + ": into which group?", items, does);
    if (cancelled != null) m.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(x -> {
      m.dismiss();
      cancelled.run();
    });
  }

  /** The ticked texts into one of the program's groups (or out of their group). */
  void moveAllMenu(final List<PromptVault.SogniSection> picked, final Runnable after) {
    List<String> items = new java.util.ArrayList<String>();
    List<Runnable> does = new java.util.ArrayList<Runnable>();
    try {
      for (final PromptVault.SectionGroup g : this.vault().sectionGroups(this.app)) {
        items.add(g.name);
        does.add(() -> this.inBackground("Moving " + picked.size() + "\u2026", () -> SectionCollection.moveAllToGroup(this.vault(), picked, g.name), after));
      }
    } catch (Exception ignored) {
      // no groups listed
    }
    items.add(SectionCollection.OUT_OF_GROUP);
    does.add(() -> this.inBackground("Moving " + picked.size() + "\u2026", () -> SectionCollection.moveAllToGroup(this.vault(), picked, ""), after));
    this.menu(SectionCollection.MOVE + " (" + picked.size() + ")", items, does);
  }

  /** Work off the screen's thread (`saying` meanwhile); what it said shown, the collection and `after` done then. */
  void inBackground(String saying, final java.util.concurrent.Callable<String> work, final Runnable after) {
    this.say(saying);
    new Thread(() -> {
      String r;
      try {
        r = work.call();
      } catch (Exception ex) {
        r = "Could not move: " + ex.getMessage();
      }
      final String fr = r;
      this.activity.runOnUiThread(() -> {
        this.say(lastSaid = fr);
        this.ticked.clear();
        this.refresh();
        if (after != null) after.run();
      });
    }, "pulsekit-sections-move").start();
  }

  /** The recent search terms' file (each search kept, the newest first). */
  java.io.File termsFile() {
    return new java.io.File(new java.io.File(this.activity.getFilesDir(), "sogni"), "search-terms.txt");
  }

  /** A search field that lists the recent terms (shown when it is tapped, narrowed as one types). */
  android.widget.AutoCompleteTextView termField(String tag) {
    final android.widget.AutoCompleteTextView t = new android.widget.AutoCompleteTextView(this.activity);
    t.setHint("Group or section");
    t.setSingleLine(true);
    t.setTag(tag);
    t.setThreshold(1);
    t.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
    t.setAdapter(new android.widget.ArrayAdapter<String>(this.activity, android.R.layout.simple_dropdown_item_1line, SectionCollection.recentTerms(this.termsFile())));
    t.setOnClickListener(v -> {
      if (t.getText().length() == 0 && t.getAdapter() != null && t.getAdapter().getCount() > 0) t.showDropDown();
    });
    t.setOnFocusChangeListener((v, has) -> {
      if (has && t.getText().length() == 0 && t.getAdapter() != null && t.getAdapter().getCount() > 0 && t.getWindowToken() != null) t.post(t::showDropDown);
    });
    return t;
  }

  /** The term kept, and the field's list made again with it first. */
  void remember(android.widget.AutoCompleteTextView t, String term) {
    if (term == null || term.isEmpty()) return;
    SectionCollection.rememberTerm(this.termsFile(), term);
    t.setAdapter(new android.widget.ArrayAdapter<String>(this.activity, android.R.layout.simple_dropdown_item_1line, SectionCollection.recentTerms(this.termsFile())));
  }

  /** A list of items as a menu, each with what it does. */
  AlertDialog menu(String title, final List<String> items, final List<Runnable> does) {
    lastMenu = new AlertDialog.Builder(this.activity).setTitle(title).setItems(items.toArray(new String[0]), (d, w) -> does.get(w).run())
        .setNegativeButton("Cancel", null).show();
    return lastMenu;
  }

  void sectionMenu(View at, final PromptVault.SogniSection s, final EditText text) {
    List<String> items = new java.util.ArrayList<String>();
    List<Runnable> does = new java.util.ArrayList<Runnable>();
    if (text != null) {
      items.add(SectionCollection.SAVE);
      does.add(() -> {
        try {
          String bad = SectionCollection.save(this.vault(), s, text.getText().toString());
          if (bad != null) this.say(bad);
        } catch (Exception ex) {
          this.say("Could not save the section: " + ex.getMessage());
        }
        this.refresh();
      });
    }
    if (text == null) {
      // (A group's row has no text box: Edit opens its prompt in one, Save keeps it.)
      items.add(SectionCollection.FULL_EDIT);
      does.add(() -> this.editPrompt(s, null));
    }
    items.add(SectionCollection.CUT);
    does.add(() -> this.hold(s, true));
    items.add(SectionCollection.COPY);
    does.add(() -> this.hold(s, false));
    if (SectionCollection.clip != null) {
      items.add(SectionCollection.PASTE);
      does.add(() -> this.pasteInto(s.group));
    }
    items.add(SectionCollection.SEND);
    does.add(() -> this.sendMenu(s, false));
    items.add(SectionCollection.SEND_GROUP);
    does.add(() -> this.sendMenu(s, true));
    items.add(SectionCollection.DELETE);
    does.add(() -> this.confirm(SectionCollection.deleteAsk(s), () -> {
      try {
        this.vault().deleteSogniSection(s.id);
      } catch (Exception ex) {
        this.say("Could not delete the section: " + ex.getMessage());
      }
      this.refresh();
    }));
    items.add(SectionCollection.MOVE + "\u2026");
    does.add(() -> this.moveMenu(s));
    items.add(SectionCollection.EDIT_NAME);
    does.add(() -> this.editData(s));
    // Avatar data (a person's fields): Open in Avatar editor.
    final java.util.Map<String, String> f = SogniSections.read(s.text == null ? "" : s.text);
    final String prompt = f.containsKey("--prompt") ? f.get("--prompt") : s.text;
    if (this.activity instanceof MainActivity && AvatarScan.looksAvatar(prompt)) {
      items.add(LogsScreen.AVATAR_EDITOR);
      does.add(() -> AvatarEditorScreen.show((MainActivity) this.activity, AvatarScan.fromSection(s, prompt)));
    }
    // Move to Actions / Backgrounds: its text into SogniChat's tables, out of the sections.
    for (final int kind : SectionCollection.targets(this.app)) {
      items.add(SectionCollection.toLabel(kind));
      does.add(() -> this.toPart(s, kind));
    }
    this.menu(SogniSections.label(s), items, does);
  }

  /** Cut or Copy: the section held for Paste, its text on the clipboard too. */
  void hold(PromptVault.SogniSection s, boolean cut) {
    String said = SectionCollection.hold(s, cut);
    try {
      android.content.ClipboardManager cm = (android.content.ClipboardManager) this.activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
      if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("section", s.text == null ? "" : s.text.trim()));
    } catch (Exception ignored) {
      // held for Paste all the same
    }
    this.say(said);
  }

  /** Paste: the section cut or copied into this program's group ("" none). */
  void pasteInto(String group) {
    try {
      this.say(SectionCollection.paste(this.vault(), this.app, group));
    } catch (Exception ex) {
      this.say("Could not paste: " + ex.getMessage());
    }
    this.refresh();
  }

  /** Send to other program (`toGroup`: then one of its groups): the program picked, then its group. */
  void sendMenu(final PromptVault.SogniSection s, final boolean toGroup) {
    final List<String> programs;
    try {
      programs = SectionCollection.programs(this.vault(), this.app);
    } catch (Exception ex) {
      this.say("Could not read the programs: " + ex.getMessage());
      return;
    }
    List<Runnable> does = new java.util.ArrayList<Runnable>();
    for (final String p : programs) does.add(() -> {
      if (!toGroup) {
        this.sendTo(s, p, "");
        return;
      }
      List<String> groups = new java.util.ArrayList<String>();
      List<Runnable> into = new java.util.ArrayList<Runnable>();
      try {
        for (final PromptVault.SectionGroup g : this.vault().sectionGroups(p)) {
          groups.add(g.name);
          into.add(() -> this.sendTo(s, p, g.name));
        }
      } catch (Exception ignored) {
        // none listed
      }
      if (groups.isEmpty()) {
        this.say(p + " has no groups yet (its Section Collection's Add new group makes one)");
        return;
      }
      this.menu(SectionCollection.PICK_GROUP + " (" + p + ")", groups, into);
    });
    this.menu(SectionCollection.PICK_PROGRAM, programs, does);
  }

  void sendTo(PromptVault.SogniSection s, String program, String group) {
    try {
      this.say(SectionCollection.send(this.vault(), s, program, group));
    } catch (Exception ex) {
      this.say("Could not send it: " + ex.getMessage());
    }
  }

  /** Move into group: the groups (not its own), and Take out of the group when it is in one. */
  void moveMenu(final PromptVault.SogniSection s) {
    List<String> items = new java.util.ArrayList<String>();
    List<Runnable> does = new java.util.ArrayList<Runnable>();
    try {
      for (final PromptVault.SectionGroup g : this.vault().sectionGroups(this.app)) {
        if (SectionCollection.same(g.name, s.group)) continue;
        items.add(g.name);
        does.add(() -> this.moveTo(s, g.name));
      }
    } catch (Exception ignored) {
      // no groups listed
    }
    if (s.group != null && !s.group.trim().isEmpty()) {
      items.add(SectionCollection.OUT_OF_GROUP);
      does.add(() -> this.moveTo(s, ""));
    }
    if (items.isEmpty()) {
      this.say(SectionCollection.NO_GROUPS);
      return;
    }
    this.menu(SectionCollection.MOVE, items, does);
  }

  static final String REMOVE_DUPLICATES = "Remove duplicate entries", EXPORT = "Export";

  /** Clear group: the entries added in the program's last save of answers, or all of them, deleted (asked first); the group kept. */
  void clearGroup(final String name) {
    final PromptVault v;
    try {
      v = this.vault();
    } catch (Exception ex) {
      this.say("Could not read the sections: " + ex.getMessage());
      return;
    }
    final List<PromptVault.SogniSection> all = SectionCollection.inGroup(v, this.app, name);
    if (all.isEmpty()) {
      this.say(name + ": no entries");
      return;
    }
    final List<PromptVault.SogniSection> last = SectionCollection.lastBatch(v, this.app, name);
    List<String> items = new java.util.ArrayList<String>();
    List<Runnable> does = new java.util.ArrayList<Runnable>();
    if (!last.isEmpty() && last.size() < all.size()) {
      items.add(SectionCollection.CLEAR_LAST + " (" + last.size() + ", " + SectionCollection.addedWhen(last) + ")");
      does.add(() -> this.confirm(SectionCollection.clearAsk(name, last, true), () -> this.cleared(v, name, last)));
    }
    items.add(SectionCollection.CLEAR_ALL + " (" + all.size() + ")");
    does.add(() -> this.confirm(SectionCollection.clearAsk(name, all, false), () -> this.cleared(v, name, all)));
    this.menu(SectionCollection.CLEAR + ": " + name, items, does);
  }

  void cleared(PromptVault v, String name, List<PromptVault.SogniSection> secs) {
    int gone;
    try {
      gone = SectionCollection.clear(v, this.app, name, secs);
    } catch (Exception ex) {
      this.say("Could not delete: " + ex.getMessage());
      return;
    }
    lastSaid = name + ": " + gone + (gone == 1 ? " entry" : " entries") + " deleted";
    this.say(lastSaid);
    this.refresh();
  }
  static final String OLDER_VERSIONS = "Keep newest version of each answer";

  /** The sections deleted with one save; how many went. */
  static int deleteAll(PromptVault v, List<PromptVault.SogniSection> secs) {
    if (v == null) return 0;
    java.util.List<Long> ids = new java.util.ArrayList<Long>();
    for (PromptVault.SogniSection x : secs) ids.add(x.id);
    try {
      return v.deleteSogniSections(ids);
    } catch (Exception ex) {
      return 0;
    }
  }
  /** What the group menu's Remove duplicates or Export said last (the tests). */
  static volatile String lastSaid;

  /** The sections zipped (a folder for each group) into Download as <name>-sections.zip, off the screen's thread. */
  void exportZip(final String name, final List<PromptVault.SogniSection> secs) {
    exportZip(this.activity, this.app, name, secs);
  }

  static void exportZip(final Activity activity, final String app, final String name, final List<PromptVault.SogniSection> secs) {
    if (!(activity instanceof MainActivity)) return;
    final MainActivity m = (MainActivity) activity;
    new Thread(() -> {
      String said;
      try {
        byte[] z = SectionCollection.zip(secs);
        String file = (app + "-" + name).replaceAll("[\\\\/:*?\"<>|\\s]+", "_") + "-sections.zip";
        String at = ArtJava.publish(m, file, z, null);
        said = at == null ? "Could not save " + file : secs.size() + (secs.size() == 1 ? " section" : " sections") + " exported: " + at;
      } catch (Exception ex) {
        said = "Could not export: " + ex.getMessage();
      }
      final String line = said;
      m.runOnUiThread(() -> {
        lastSaid = line;
        m.setNow(line);
        android.widget.Toast.makeText(m, line, android.widget.Toast.LENGTH_LONG).show();
      });
    }, "pulsekit-sections-export").start();
  }

  void groupMenu(View at, final SectionCollection.Group g) {
    List<String> items = new java.util.ArrayList<String>();
    List<Runnable> does = new java.util.ArrayList<Runnable>();
    items.add(SectionCollection.DELETE);
    does.add(() -> this.confirm(SectionCollection.deleteGroupAsk(g), () -> {
      try {
        this.vault().deleteSectionGroup(this.app, g.name);
      } catch (Exception ex) {
        this.say("Could not delete the group: " + ex.getMessage());
      }
      this.refresh();
    }));
    // Clear group: its entries deleted, the group kept (those of the last save of answers, or all).
    items.add(SectionCollection.CLEAR);
    does.add(() -> this.clearGroup(g.name));
    if (SectionCollection.clip != null) {
      items.add(SectionCollection.PASTE);
      does.add(() -> this.pasteInto(g.name));
    }
    items.add(SectionCollection.RENAME);
    does.add(() -> this.ask(SectionCollection.RENAME, SectionCollection.GROUP_NAME, g.name, SectionCollection.DESCRIPTION, g.note, false, "OK", "Cancel", (name, note) -> {
      if (name.trim().isEmpty()) return;
      try {
        if (!name.trim().equalsIgnoreCase(g.name)) {
          if (this.open.remove(g.name.toLowerCase(java.util.Locale.ROOT))) this.open.add(name.trim().toLowerCase(java.util.Locale.ROOT));
          this.vault().renameSectionGroup(this.app, g.name, name);
        }
        this.vault().addSectionGroup(this.app, name, note);
      } catch (Exception ex) {
        this.say("Could not rename the group: " + ex.getMessage());
      }
      this.refresh();
    }));
    // Remove duplicate entries: the group's sections with the same prompt as an earlier one, deleted (asked first).
    items.add(REMOVE_DUPLICATES);
    does.add(() -> {
      final List<PromptVault.SogniSection> dups = SectionCollection.duplicates(g.sections);
      if (dups.isEmpty()) {
        this.say(g.name + ": no duplicate entries");
        return;
      }
      this.confirm(g.name + " has " + dups.size() + (dups.size() == 1 ? " entry" : " entries") + " with the same prompt as another in it. Delete " + (dups.size() == 1 ? "it" : "them") + " (the first of each kept)?", () -> {
        int gone = 0;
        try {
          PromptVault v = this.vault();
          v.holdSaves();
          try {
            for (PromptVault.SogniSection x : dups) if (v.deleteSogniSection(x.id)) gone++;
          } finally {
            v.releaseSaves();
          }
        } catch (Exception ex) {
          this.say("Could not delete: " + ex.getMessage());
        }
        lastSaid = g.name + ": " + gone + (gone == 1 ? " duplicate entry" : " duplicate entries") + " deleted";
        this.say(lastSaid);
        this.refresh();
      });
    });
    // Keep newest versions: the same answer's older sections in the group (a rescan stored it again), deleted (asked first).
    items.add(OLDER_VERSIONS);
    does.add(() -> {
      final List<PromptVault.SogniSection> older = SectionCollection.olderVersions(g.sections);
      if (older.isEmpty()) {
        this.say(g.name + ": one version of each answer already");
        return;
      }
      this.confirm(g.name + " has " + older.size() + (older.size() == 1 ? " older version" : " older versions") + " of answers that are in it again with a newer text. Delete "
          + (older.size() == 1 ? "it" : "them") + " (the newest of each kept)?", () -> {
        PromptVault v;
        try {
          v = this.vault();
        } catch (Exception ex) {
          this.say("Could not delete: " + ex.getMessage());
          return;
        }
        int gone = deleteAll(v, older);
        lastSaid = g.name + ": " + gone + (gone == 1 ? " older version" : " older versions") + " deleted";
        this.say(lastSaid);
        this.refresh();
      });
    });
    // Export: the group's sections as text files in a zip (Download).
    items.add(EXPORT);
    does.add(() -> this.exportZip(g.name, g.sections));
    // Rescan: the group's sections looked through with a word list (or all), those with its words moved into their groups.
    items.add(SectionCollection.RESCAN);
    does.add(() -> this.rescan(g.name));
    // Search: this group's texts only, in a window of its own.
    items.add(SectionCollection.GROUP_SEARCH);
    does.add(() -> this.groupSearch(g.name));
    // Send all to…: the group's every text to another page (picked, OK), then into which group (or by word lists).
    items.add(SectionCollection.SEND_ALL);
    does.add(() -> this.sendAll(g.name));
    // Add new section: the form with this group picked.
    items.add(SectionCollection.ADD_SECTION);
    does.add(() -> this.addSection(g.name));
    this.menu(g.name, items, does);
  }

  /** Send all to…: the page picked from a list (OK), then its group asked (Cancel still possible), all moved off the screen's thread. */
  void sendAll(final String group) {
    final int[] tg = SectionCollection.targets(this.app);
    String[] names = new String[tg.length];
    for (int k = 0; k < tg.length; k++) names[k] = SectionCollection.pageName(tg[k]);
    final int[] pick = {0};
    lastMenu = new AlertDialog.Builder(this.activity).setTitle(SectionCollection.SEND_ALL.replace("\u2026", "") + " (" + group + ")")
        .setSingleChoiceItems(names, 0, (d, w) -> pick[0] = w)
        .setPositiveButton("OK", (d, w) -> {
          final List<PromptVault.SogniSection> secs;
          try {
            secs = SectionCollection.inGroup(this.vault(), this.app, group);
          } catch (Exception ex) {
            this.say(lastSaid = "Could not move: " + ex.getMessage());
            return;
          }
          if (secs.isEmpty()) {
            this.say(lastSaid = group + ": nothing to send");
            return;
          }
          final int kind = tg[pick[0]];
          this.askPartGroup(kind, secs.size(), g -> this.inBackground("Moving " + secs.size() + "\u2026", () -> SectionCollection.moveAllTo(this.vault(), secs, kind, g), null), null);
        })
        .setNegativeButton("Cancel", null).show();
  }

  /** Rescan: which word list (All word lists first), then the plan looked for off the screen's thread, asked, done. */
  void rescan(final String group) {
    final List<String> lists = new java.util.ArrayList<String>();
    lists.add(WordLists.ALL);
    lists.addAll(WordLists.names());
    if (lists.size() == 1) {
      this.say("No word lists yet: File > Word lists makes one");
      return;
    }
    List<String> items = new java.util.ArrayList<String>();
    List<Runnable> does = new java.util.ArrayList<Runnable>();
    // (A program's group: every tab's lists too, the Action and Background matches moved to those tables.)
    items.add(SectionCollection.rescanEveryLabel(this.app));
    does.add(() -> this.rescanEvery(group));
    for (final String l : lists) {
      items.add(WordLists.ALL.equals(l) ? WordLists.ALL_LABEL : l);
      does.add(() -> this.rescanWith(group, l));
    }
    this.menu(SectionCollection.RESCAN + " " + group + ": which word list?", items, does);
  }

  /** Rescan with every tab's lists: the plan made off the screen's thread, asked, then done. */
  void rescanEvery(final String group) {
    this.say("Rescanning " + group + "\u2026");
    new Thread(() -> {
      List<Object[]> plan = null;
      int all = 0;
      String bad = null;
      PromptVault v = null;
      try {
        v = this.vault();
        all = SectionCollection.inGroup(v, this.app, group).size();
        plan = SectionCollection.rescanEveryPlan(v, this.app, group);
      } catch (Exception ex) {
        bad = "Could not rescan: " + ex.getMessage();
      }
      final List<Object[]> fplan = plan;
      final int fall = all;
      final String fbad = bad;
      this.activity.runOnUiThread(() -> {
        if (fbad != null || fplan.isEmpty()) {
          this.say(lastSaid = fbad != null ? fbad : group + ": no entry has words of the word lists");
          return;
        }
        lastAsk = new AlertDialog.Builder(this.activity).setTitle(SectionCollection.RESCAN + " " + group).setMessage(SectionCollection.rescanEveryAsk(this.app, group, fall, fplan))
            .setPositiveButton("Move", (d, w) -> this.inBackground("Moving " + fplan.size() + "\u2026", () -> SectionCollection.rescanEvery(this.vault(), this.app, group, fplan), null))
            .setNegativeButton("Cancel", null).show();
      });
    }, "pulsekit-rescan-every").start();
  }

  void rescanWith(final String group, final String list) {
    this.say("Rescanning " + group + "\u2026");
    new Thread(() -> {
      String bad = null;
      List<Object[]> plan = null;
      int all = 0;
      PromptVault v = null;
      try {
        v = this.vault();
        all = SectionCollection.inGroup(v, this.app, group).size();
        plan = SectionCollection.rescanPlan(v, this.app, group, list);
      } catch (Exception ex) {
        bad = "Could not rescan: " + ex.getMessage();
      }
      final String fbad = bad;
      final List<Object[]> fplan = plan;
      final int fall = all;
      final PromptVault fv = v;
      this.activity.runOnUiThread(() -> {
        if (fbad != null) {
          this.say(lastSaid = fbad);
          return;
        }
        if (fplan.isEmpty()) {
          this.say(lastSaid = group + ": no entry has words of " + WordLists.shown(list) + " (other than " + group + "'s own)");
          return;
        }
        lastAsk = new AlertDialog.Builder(this.activity).setTitle(SectionCollection.RESCAN + " " + group).setMessage(SectionCollection.rescanAsk(group, list, fall, fplan))
            .setPositiveButton("Move", (d, w) -> new Thread(() -> {
              String said;
              try {
                said = SectionCollection.rescan(fv, this.app, group, fplan);
              } catch (Exception ex) {
                said = "Could not rescan: " + ex.getMessage();
              }
              final String fs = said;
              this.activity.runOnUiThread(() -> {
                this.say(lastSaid = fs);
                this.refresh();
              });
            }, "pulsekit-rescan").start()).setNegativeButton("Cancel", null).show();
      });
    }, "pulsekit-rescan-plan").start();
  }
}
