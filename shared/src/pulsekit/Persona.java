package pulsekit;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Persona (Params of Sogni_RTV and SogniPedit): an Avatars collection's subcollection (or its root) used as a character.
 * Its pictures go in as reference pictures after the run's own (the free reference rows after the last one used),
 * and its avatar text (a .txt in it, e.g. an answer's _Avatar file) goes before the prompt, with the pictures named,
 * so the same person keeps their look in every run. Pulsekit's own: taken off the run's arguments.
 */
public final class Persona {
  private Persona() {}

  public static final String TOKEN = "--persona";
  public static final String LABEL = "Persona (Avatars collection): a subcollection's pictures as references after yours, its avatar text before the prompt";
  public static final String HINT = "e.g. Redheads (a subcollection of Avatars), or Avatars for its root; empty: none";
  public static final String COLLECTION = "Avatars";

  /** Where a reference row's file is: a picture file the program can read (copied from a picked folder, say), or null. */
  public interface Fetch {
    File file(MediaCollections.Entry e);
  }

  /** What apply said (the run's log), and the last run's, for the tests. */
  public static volatile String said;

  /** The Avatars collection's container named `name` ("Avatars", "Redheads", "Avatars › Redheads", "Avatars/Redheads"), or null. */
  public static MediaCollections.Container find(String name) {
    MediaCollections.Collection c = MediaCollections.named(COLLECTION);
    if (c == null || name == null || name.trim().isEmpty()) return null;
    String want = norm(name);
    for (MediaCollections.Container k : MediaCollections.containers(c)) {
      String path = norm(MediaCollections.path(c, k));
      if (path.equals(want) || norm(k.name).equals(want) || path.equals(norm(COLLECTION + " " + name))) return k;
    }
    return null;
  }

  static String norm(String s) {
    return s.toLowerCase(Locale.ROOT).replaceAll("[›>/|\\\\]+", " ").replaceAll("\\s+", " ").trim();
  }

  /**
   * The run's arguments with the persona put in: its pictures as --refN (at most `maxPictures` pictures in all, in the
   * `slots` rows), its text before --prompt. `argv` changed in place; what was done said in `said` (null when no persona).
   */
  public static void apply(List<String> argv, int slots, int maxPictures, Fetch fetch) {
    said = null;
    if (argv == null) return;
    String name = take(argv);
    if (name == null) return;
    MediaCollections.Container k = find(name);
    if (k == null) {
      said = "Persona " + name + ": no such subcollection in " + COLLECTION + " (add pictures to it with a picture's long press: Add to Avatars Collection)";
      return;
    }
    // The rows used, and the pictures in them (numbered <Picture 1>, <Picture 2>... in row order).
    int last = 0, pictures = 0;
    for (int i = 0; i + 1 < argv.size(); i++) {
      String a = argv.get(i);
      if (!a.matches("--ref\\d+")) continue;
      int n = Integer.parseInt(a.substring(5));
      last = Math.max(last, n);
      if (MediaDir.kind(argv.get(i + 1)) == MediaDir.PICTURE) pictures++;
    }
    List<String> labels = new ArrayList<String>();
    int slot = last;
    int skipped = 0;
    String text = null;
    for (MediaCollections.Entry e : k.entries) {
      boolean picture = MediaDir.kind(e.name) == MediaDir.PICTURE;
      if (!picture) {
        if (text == null && e.name.toLowerCase(Locale.ROOT).endsWith(".txt")) {
          File f = fetch == null ? null : fetch.file(e);
          if (f != null) text = textOf(f);
        }
        continue;
      }
      if (slot >= slots || pictures >= maxPictures) {
        skipped++;
        continue;
      }
      File f = fetch == null ? null : fetch.file(e);
      if (f == null) {
        skipped++;
        continue;
      }
      slot++;
      pictures++;
      argv.add("--ref" + slot);
      argv.add(f.getAbsolutePath());
      labels.add("<Picture " + pictures + ">");
    }
    // Before the prompt: who the pictures show, and their avatar text.
    String lead = labels.isEmpty() ? "" : (labels.size() == 1 ? labels.get(0) + " shows" : String.join(", ", labels) + " show") + " the same person (" + k.name + "); keep their face and look.";
    if (text != null && !text.isEmpty()) lead = (lead.isEmpty() ? "" : lead + " ") + "They are: " + text;
    if (!lead.isEmpty()) {
      int p = argv.indexOf("--prompt");
      if (p >= 0 && p + 1 < argv.size()) argv.set(p + 1, lead + " " + argv.get(p + 1));
      else {
        argv.add("--prompt");
        argv.add(lead);
      }
    }
    said = "Persona " + k.name + ": " + labels.size() + " picture" + (labels.size() == 1 ? "" : "s") + (labels.isEmpty() ? "" : " as " + labels.get(0) + (labels.size() > 1 ? " to " + labels.get(labels.size() - 1) : ""))
        + (text != null && !text.isEmpty() ? ", its avatar text before the prompt" : ", no avatar text in it") + (skipped > 0 ? "; " + skipped + " left out (no free reference row, or not found)" : "");
  }

  /** The run's persona name taken off `argv` (null: none given). */
  static String take(List<String> argv) {
    int at = argv == null ? -1 : argv.indexOf(TOKEN);
    if (at < 0) return null;
    String name = at + 1 < argv.size() && !argv.get(at + 1).startsWith("--") ? argv.get(at + 1).trim() : "";
    argv.remove(at);
    if (at < argv.size() && !argv.get(at).startsWith("--")) argv.remove(at);
    return name.isEmpty() ? null : name;
  }

  /**
   * SogniPedit (Krea 2: --image the picture edited, --image2 a second reference): the persona's first picture as
   * --image2 when it is free (with no --image it is the picture edited), its avatar text before the prompt.
   */
  public static void applyPedit(List<String> argv, Fetch fetch) {
    said = null;
    String name = take(argv);
    if (name == null) return;
    MediaCollections.Container k = find(name);
    if (k == null) {
      said = "Persona " + name + ": no such subcollection in " + COLLECTION + " (add pictures to it with a picture's long press: Add to Avatars Collection)";
      return;
    }
    boolean edited = given(argv, "--image"), second = given(argv, "--image2");
    String picture = null, text = null;
    for (MediaCollections.Entry e : k.entries) {
      boolean pic = MediaDir.kind(e.name) == MediaDir.PICTURE;
      if (pic && picture == null && !second) {
        File f = fetch == null ? null : fetch.file(e);
        if (f != null) picture = f.getAbsolutePath();
      } else if (!pic && text == null && e.name.toLowerCase(Locale.ROOT).endsWith(".txt")) {
        File f = fetch == null ? null : fetch.file(e);
        if (f != null) text = textOf(f);
      }
    }
    if (picture != null) {
      argv.add("--image2");
      argv.add(picture);
    }
    String lead = picture == null ? "" : edited ? "Give the person the face and look of the person in the second picture (" + k.name + ")." : "Keep the person's face and look (" + k.name + ").";
    if (text != null && !text.isEmpty()) lead = (lead.isEmpty() ? "" : lead + " ") + "They are: " + text;
    if (!lead.isEmpty()) {
      int p = argv.indexOf("--prompt");
      if (p >= 0 && p + 1 < argv.size()) argv.set(p + 1, lead + " " + argv.get(p + 1));
      else {
        argv.add("--prompt");
        argv.add(lead);
      }
    }
    said = "Persona " + k.name + ": " + (picture != null ? "its first picture as " + (edited ? "reference 2" : "the picture edited") : second ? "no picture (reference 2 is used)" : "no picture in it")
        + (text != null && !text.isEmpty() ? ", its avatar text before the prompt" : ", no avatar text in it");
  }

  static boolean given(List<String> argv, String flag) {
    int i = argv.indexOf(flag);
    return i >= 0 && i + 1 < argv.size() && !argv.get(i + 1).startsWith("--") && !argv.get(i + 1).trim().isEmpty();
  }

  /** A text file's words as one line (its markdown's stars and bullets left out). */
  static String textOf(File f) {
    try {
      String t = new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8);
      // (Heading lines, "**Hair**", left out: the fields under them say what they are.)
      t = t.replaceAll("(?m)^\\s*\\*\\*[^*]+\\*\\*\\s*:?\\s*$", "");
      return t.replace("*", "").replaceAll("(?m)^\\s*[-+]\\s+", "").replaceAll("\\s+", " ").trim();
    } catch (Exception ex) {
      return null;
    }
  }
}
