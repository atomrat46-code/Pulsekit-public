package pulsekit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A batch log's Randomize: a character made of the properties (Skin, Eyes, Hair...) of random texts of the batch,
 * each property taken from a text picked at random among those that have it.
 */
public final class RandomTraits {
  private RandomTraits() {}

  public static final String BUTTON = "Randomize", CREATE = "Create", TITLE = "Randomized character";
  /** How many of the batch's texts are drawn from. */
  public static final int DRAWN = 12;

  static final Pattern HEADING = Pattern.compile("^\\s*(?:[*\\-+]\\s+)?\\*\\*([^*]+?):?\\*\\*:?\\s*$");
  static final Pattern FIELD = Pattern.compile("^\\s*[*\\-+]\\s+\\*\\*([^*]+?):?\\*\\*:?\\s*(.*)$");

  /** A property's name as shown: "eye color" and "Eye Color:" are one ("Eye color"). */
  /** Names for one section ("Attire", "Outfit": Clothing): their texts in one list, the name the most common one's. */
  public static final String[][] SAME_NAME = {{"Clothing", "attire", "outfit", "clothes", "clothing", "garment", "garments", "wardrobe", "apparel", "dress", "top", "shirt", "blouse"},
      {"Jewelry", "jewelry", "jewellery"}, {"Earrings", "earring", "earrings"}, {"Necklace", "necklace", "necklaces"}, {"Glasses", "glasses", "eyeglasses", "eyewear", "spectacles"},
      {"Lips", "lip", "lips"}, {"Eyebrows", "eyebrow", "eyebrows", "brows"}, {"Eyelashes", "eyelash", "eyelashes", "lashes"}, {"Hair", "hair", "hairstyle", "hair style", "hairdo"},
      {"Skin", "skin", "complexion", "skin tone"}, {"Makeup", "makeup", "make-up", "make up"}, {"Headwear", "headwear", "hat", "hats", "headpiece"}};

  /** A property's name as shown, its other names one ("eye color" and "Eye Color:" are "Eye color"; "Attire" is Clothing). */
  public static String key(String label) {
    String k = label == null ? "" : label.replaceAll("[:*]+", " ").replaceAll("\\s+", " ").trim();
    if (k.isEmpty()) return k;
    k = k.toLowerCase(Locale.ROOT);
    for (String[] g : SAME_NAME) for (int i = 1; i < g.length; i++) if (g[i].equals(k)) return g[0];
    return Character.toUpperCase(k.charAt(0)) + k.substring(1);
  }

  /** A text's properties (name -> its text): each field ("* **Hair:** ..." and the lines under it), and a heading's own sentences. */
  public static Map<String, String> properties(String text) {
    Map<String, String> out = new LinkedHashMap<String, String>();
    if (text == null) return out;
    String name = null;
    StringBuilder body = new StringBuilder();
    for (String line : text.replace("\r", "").split("\n")) {
      Matcher f = FIELD.matcher(line), h = HEADING.matcher(line);
      if (f.matches() || h.matches()) {
        put(out, name, body);
        name = f.matches() ? f.group(1) : h.group(1);
        body.setLength(0);
        if (f.matches() && !f.group(2).trim().isEmpty()) body.append(f.group(2).trim());
        continue;
      }
      if (line.trim().isEmpty() || name == null) continue;
      body.append(body.length() == 0 ? "" : " ").append(line.trim().replaceAll("^[*\\-+]\\s+", ""));
    }
    put(out, name, body);
    return out;
  }

  static void put(Map<String, String> out, String name, StringBuilder body) {
    String b = body.toString().replace("**", "").trim();
    if (name == null || b.isEmpty()) return;
    String k = key(name);
    if (!out.containsKey(k)) out.put(k, b);
  }

  /** The properties of `texts`, the most common first ({name, how many texts have it}). */
  public static List<Object[]> choices(List<Map<String, String>> texts) {
    Map<String, Integer> count = new LinkedHashMap<String, Integer>();
    for (Map<String, String> t : texts) for (String k : t.keySet()) count.put(k, count.containsKey(k) ? count.get(k) + 1 : 1);
    List<Object[]> out = new ArrayList<Object[]>();
    for (Map.Entry<String, Integer> e : count.entrySet()) out.add(new Object[] {e.getKey(), e.getValue()});
    java.util.Collections.sort(out, (a, b) -> Integer.compare((Integer) b[1], (Integer) a[1]));
    return out;
  }

  /** The properties Configure lists before any Randomize was seen (Randomize adds what it finds). */
  public static final String[] COMMON = {"Hair", "Eyes", "Eyebrows", "Nose", "Mouth", "Lips", "Skin", "Face", "Expression", "Clothing", "Jewelry", "Earrings", "Glasses", "Accessories", "Makeup", "Nails"};

  /** Random avatar (SogniChat's Avatar tab): one character made after every this many avatar texts. */
  public static final int EVERY = 10;
  /** The properties left out (unticked in Randomize or in Random avatar's Configure; set by the app). */
  public static final java.util.Set<String> OFF = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
  static final List<Map<String, String>> RECENT = new ArrayList<Map<String, String>>();

  /** Random avatar: this avatar text kept; the EVERY-th makes a character from the last EVERY (its text), else null. */
  public static synchronized String after(String avatarText) {
    Map<String, String> p = properties(avatarText);
    if (p.isEmpty()) return null;
    RECENT.add(p);
    if (RECENT.size() < EVERY) return null;
    List<String> chosen = new ArrayList<String>();
    for (Object[] c : choices(RECENT)) if (!OFF.contains((String) c[0])) chosen.add((String) c[0]);
    String made = chosen.isEmpty() ? null : create(RECENT, chosen, new Random());
    RECENT.clear();
    return made;
  }

  /** A new batch: the avatar texts counted from none again. */
  public static synchronized void restart() {
    RECENT.clear();
  }

  /** The character: each chosen property from one of the texts that have it, picked at random. */
  /** Words that name the same part ("top" is clothing, "necklace" jewelry): a property of one is not written twice. */
  static final String[][] SAME = {{"clothing", "clothes", "top", "shirt", "blouse", "dress", "outfit", "attire", "garment", "garments", "sweater", "jacket", "wear"},
      {"jewelry", "jewellery", "necklace", "earrings", "earring", "bracelet", "choker", "pendant"}, {"face", "facial", "complexion"}, {"hair", "hairstyle"}};
  static final java.util.Set<String> FILLER = new java.util.HashSet<String>(java.util.Arrays.asList("and", "of", "the", "her", "details", "features", "detail", "other", "overall", "head"));

  /** The parts a property names ("Nose and mouth": nose, mouth; "Top": clothing). */
  static java.util.Set<String> parts(String property) {
    java.util.Set<String> out = new java.util.HashSet<String>();
    for (String w : property.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
      if (w.isEmpty() || FILLER.contains(w)) continue;
      String part = w;
      for (String[] g : SAME) for (String x : g) if (x.equals(w)) part = g[0];
      out.add(part);
    }
    return out;
  }

  public static String create(List<Map<String, String>> texts, List<String> chosen, Random random) {
    StringBuilder sb = new StringBuilder("**").append(TITLE).append("**\n");
    // (A property of a part written already left out: "Hair and Head" after Hair, "Mouth" after "Nose and mouth", "Top" after Clothing.)
    java.util.Set<String> written = new java.util.HashSet<String>();
    for (String k : chosen) {
      java.util.Set<String> ps = parts(k);
      boolean twice = false;
      for (String p : ps) twice |= written.contains(p);
      if (twice) continue;
      List<String> have = new ArrayList<String>();
      for (Map<String, String> t : texts) if (t.containsKey(k)) have.add(t.get(k));
      if (have.isEmpty()) continue;
      written.addAll(ps);
      sb.append("*   **").append(k).append(":** ").append(have.get(random.nextInt(have.size()))).append('\n');
    }
    return sb.toString().trim() + "\n";
  }
}
