package pulsekit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Avatar editor's Scan: an input folder's files, a batch log entry's files or a program's group read for
 * avatar and action information. An answer's texts ("X_Avatar12.txt", "X_Action5.txt", "X_Background9.txt") make
 * one profile with their pictures found by name ("X_Avatar_img12.png", "X_Action_img5.png", "X_Background_img9.png",
 * and its autosend pictures "X_..._autosend.png"); a Random_Avatar file is one of its own; a group's avatar section
 * is one (no pictures). Nothing is saved: the results are listed, and one picked is loaded into the editor.
 */
public final class AvatarScan {
  private AvatarScan() {}

  static final java.util.regex.Pattern PART = java.util.regex.Pattern.compile("(?i)^(.*)_(Avatar|Action|Background)(\\d*)\\.txt$");
  static final java.util.regex.Pattern RANDOM = java.util.regex.Pattern.compile("(?i)^(Random_Avatar\\d*)\\.txt$");

  /** A text read from where it is (a path or an address); null when it cannot be read. */
  public interface Reader {
    String text(String where) throws Exception;
  }

  public static boolean picture(String name) {
    return name != null && name.toLowerCase(java.util.Locale.ROOT).matches(".+\\.(png|jpe?g|webp|mp4|m4v|mov|webm)");
  }

  /** The profiles in `files` (name → where), in the order their first text comes. */
  public static List<AvatarDb.Entry> fromFiles(Map<String, String> files, Reader read) {
    Map<String, AvatarDb.Entry> by = new LinkedHashMap<String, AvatarDb.Entry>();
    Map<String, String> nums = new java.util.HashMap<String, String>();
    for (Map.Entry<String, String> f : files.entrySet()) {
      String name = f.getKey().replaceAll("^.*/", "");
      java.util.regex.Matcher r = RANDOM.matcher(name);
      java.util.regex.Matcher m = PART.matcher(name);
      String stem, kind, num;
      if (r.matches()) {
        stem = r.group(1);
        kind = "avatar";
        num = "";
      } else if (m.matches()) {
        stem = m.group(1);
        kind = m.group(2).toLowerCase(java.util.Locale.ROOT);
        num = m.group(3);
      } else continue;
      String text;
      try {
        text = read.text(f.getValue());
      } catch (Exception ex) {
        text = null;
      }
      if (text == null || text.trim().isEmpty()) continue;
      AvatarDb.Entry e = by.get(stem);
      if (e == null) {
        e = new AvatarDb.Entry();
        e.name = stem.replaceFirst("^answer_", "");
        e.type = r.matches() ? "random_avatar" : "avatar";
        by.put(stem, e);
      }
      if (e.get(kind).isEmpty()) {
        e.text.put(kind, text.trim());
        nums.put(stem + "\u0000" + kind, num);
      }
    }
    // The pictures, by name.
    for (Map.Entry<String, AvatarDb.Entry> s : by.entrySet()) {
      String stem = s.getKey();
      AvatarDb.Entry e = s.getValue();
      if (e.get("avatar").isEmpty() && !e.get("action").isEmpty()) e.type = "action";
      for (String kind : AvatarDb.KINDS) {
        if (e.get(kind).isEmpty()) continue;
        String num = nums.get(stem + "\u0000" + kind);
        String label = Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
        String want = "random_avatar".equals(e.type) ? stem + "_img" : stem + "_" + label + "_img" + (num == null ? "" : num);
        for (Map.Entry<String, String> f : files.entrySet()) {
          String n = f.getKey().replaceAll("^.*/", "");
          if (!picture(n) || n.toLowerCase(java.util.Locale.ROOT).contains("_autosend")) continue;
          String low = n.toLowerCase(java.util.Locale.ROOT), w = want.toLowerCase(java.util.Locale.ROOT);
          // "_img12." or "_img12_..." (not _img120).
          if (low.startsWith(w) && (low.length() == w.length() || !Character.isDigit(low.charAt(w.length())))) {
            e.orig.put(kind, f.getValue());
            break;
          }
        }
      }
      for (Map.Entry<String, String> f : files.entrySet()) {
        String n = f.getKey().replaceAll("^.*/", "");
        if (picture(n) && n.startsWith(stem + "_") && n.toLowerCase(java.util.Locale.ROOT).contains("_autosend")) e.autosend.add(new String[] {"", f.getValue()});
      }
    }
    return new ArrayList<AvatarDb.Entry>(by.values());
  }

  /** Whether a text reads as avatar data (a person's fields). */
  public static boolean looksAvatar(String text) {
    return text != null && text.matches("(?is).*\\b(hair|eyes|face|skin|subject|outfit|clothing|body|build)\\b.*");
  }

  /** A group's sections as profiles: each avatar section one (its name the section's), with its program's name. */
  public static List<AvatarDb.Entry> fromSections(List<PromptVault.SogniSection> secs) {
    List<AvatarDb.Entry> out = new ArrayList<AvatarDb.Entry>();
    for (PromptVault.SogniSection s : secs) {
      String t = s.text == null ? "" : s.text;
      Map<String, String> f = SogniSections.read(t);
      String prompt = f.containsKey("--prompt") ? f.get("--prompt") : t;
      if (!looksAvatar(prompt)) continue;
      out.add(fromSection(s, prompt));
    }
    return out;
  }

  public static AvatarDb.Entry fromSection(PromptVault.SogniSection s, String prompt) {
    AvatarDb.Entry e = new AvatarDb.Entry();
    e.name = SogniSections.label(s);
    e.type = "avatar";
    e.text.put("avatar", prompt.trim());
    return e;
  }

  /** The results of `type` ("all", "avatar", "action", "random_avatar") with `term` in a name or a text (* ? wildcards). */
  public static List<AvatarDb.Entry> filter(List<AvatarDb.Entry> all, String type, String term) {
    List<AvatarDb.Entry> out = new ArrayList<AvatarDb.Entry>();
    String t = term == null ? "" : term.trim().toLowerCase(java.util.Locale.ROOT);
    java.util.regex.Pattern p = t.isEmpty() ? null : java.util.regex.Pattern.compile(".*" + java.util.regex.Pattern.quote(t).replace("*", "\\E.*\\Q").replace("?", "\\E.\\Q") + ".*",
        java.util.regex.Pattern.DOTALL);
    for (AvatarDb.Entry e : all) {
      if ("action".equals(type) ? e.get("action").trim().isEmpty() : type != null && !type.equals("all") && !type.equals(e.type)) continue;
      if (p != null && !p.matcher((e.name + "\n" + e.get("avatar") + "\n" + e.get("action")).toLowerCase(java.util.Locale.ROOT)).matches()) continue;
      out.add(e);
    }
    return out;
  }
}
