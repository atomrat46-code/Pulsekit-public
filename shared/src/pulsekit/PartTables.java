package pulsekit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The Background and Action tables (PromptVault.parts): SogniChat's Process backgrounds only and Process
 * actions fill them, the Avatar editor's File menu opens them (Background editor, Action editor) to browse,
 * search, edit, delete and extract to a zip.
 */
public final class PartTables {
  private PartTables() {}

  /** At most this many rows listed at once (a search narrows them). */
  public static final int SHOWN = 300;

  /** The editor's title for the table: "Background editor" or "Action editor" (as Text preview's). */
  public static String title(int kind) {
    return kind == PromptVault.ACTION_PART ? AnswerParts.ACTION : AnswerParts.BACKGROUND;
  }

  /** "Background" or "Action". */
  public static String word(int kind) {
    return kind == PromptVault.ACTION_PART ? "Action" : "Background";
  }

  /** The rows with `term` in their text or answer name (* and ? as wildcards; empty: all). */
  public static List<PromptVault.PartRow> search(List<PromptVault.PartRow> rows, String term) {
    String t = term == null ? "" : term.trim().toLowerCase(Locale.ROOT);
    if (t.isEmpty()) return new ArrayList<PromptVault.PartRow>(rows);
    Pattern p = Pattern.compile(".*" + Pattern.quote(t).replace("*", "\\E.*\\Q").replace("?", "\\E.\\Q") + ".*", Pattern.DOTALL);
    List<PromptVault.PartRow> out = new ArrayList<PromptVault.PartRow>();
    for (PromptVault.PartRow r : rows) if (p.matcher((r.source + "\n" + r.text).toLowerCase(Locale.ROOT)).matches()) out.add(r);
    return out;
  }

  /** A row in a list: its answer's name and the start of its text. */
  public static String said(PromptVault.PartRow r) {
    String t = r.text == null ? "" : r.text.replaceAll("\\*\\*[^*]+\\*\\*:?", " ").replaceAll("[*#]", " ").replaceAll("\\s+", " ").trim();
    if (t.length() > 140) t = t.substring(0, 140) + "…";
    return (r.source == null || r.source.isEmpty() ? "" : r.source + "\n") + t;
  }

  /** The row's file name in a zip: "Background_12 - Testi_5.txt". */
  public static String fileName(PromptVault.PartRow r) {
    String src = r.source == null ? "" : r.source.replaceAll("\\.txt$", "").replaceAll("[\\\\/:*?\"<>|]+", "_").trim();
    return word(r.kind) + "_" + r.id + (src.isEmpty() ? "" : " - " + src) + ".txt";
  }

  /** The zip's name: "background-table.zip", "action-table.zip". */
  public static String zipName(int kind) {
    return word(kind).toLowerCase(Locale.ROOT) + "-table.zip";
  }

  /** The rows as a zip, a text file each. */
  public static void zipTo(List<PromptVault.PartRow> rows, java.io.OutputStream out) throws java.io.IOException {
    java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(out);
    java.util.Set<String> used = new java.util.HashSet<String>();
    for (PromptVault.PartRow r : rows) {
      String n = fileName(r);
      for (int k = 2; !used.add(n); k++) n = fileName(r).replaceAll("\\.txt$", "") + "-" + k + ".txt";
      zip.putNextEntry(new java.util.zip.ZipEntry(n));
      zip.write((r.text == null ? "" : r.text).getBytes(java.nio.charset.StandardCharsets.UTF_8));
      zip.closeEntry();
    }
    zip.finish();
  }

  public static byte[] zip(List<PromptVault.PartRow> rows) throws java.io.IOException {
    java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
    zipTo(rows, b);
    return b.toByteArray();
  }
}
