package pulsekit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Randomize outfit (SogniPedit's checkbox, and the chain step SogniPedit_Random_Chain): a prompt made at random from
 * the clothes, jewellery, bags and things held among a program's group names (SogniPadd's by default; words of its
 * own when it has too few), often with a random colour: "She is wearing a red leather jacket and black jeans. She is
 * carrying a tan handbag. She is holding a cup of coffee."
 */
public final class RandomOutfit {
  private RandomOutfit() {}

  /** SogniPedit's checkbox and the program whose groups the words come from (Pulsekit's, taken off the run). */
  public static final String TOKEN = "--randomize_outfit", GROUPS = "--outfit_groups";
  public static final String LABEL = "Randomize outfit: the prompt gets a random outfit too (clothes, jewellery, a bag, something held, with random colours), new for each run, from the words of the Outfit groups program's groups";
  public static final String GROUPS_LABEL = "Outfit groups: the program whose group names the random outfit is made of (empty: SogniPadd; too few clothes among them: Pulsekit's own words too)";
  public static final String GROUPS_HINT = "empty: SogniPadd";
  /** The chain step: SogniPedit run on each picture (and its _alt twin) with a random outfit prompt. */
  public static final String STEP = "SogniPedit_Random_Chain.java";
  /** What the prompt starts with when the step's Configure gives none. */
  public static final String KEEP = "Keep her face, hair, body and pose exactly the same; change only her outfit.";

  static final String[] WEAR_WORDS = {"dress", "gown", "shirt", "blouse", "top", "t-shirt", "tee", "sweater", "jumper", "cardigan", "hoodie", "jacket", "coat", "blazer", "vest",
      "skirt", "jeans", "trousers", "pants", "shorts", "leggings", "jumpsuit", "overalls", "suit", "uniform", "kimono", "robe", "bikini", "swimsuit", "lingerie", "corset",
      "boots", "shoes", "heels", "sneakers", "sandals", "loafers", "stockings", "tights", "socks", "hat", "cap", "beanie", "beret", "scarf", "gloves", "belt", "tie",
      "glasses", "sunglasses", "apron", "cape", "poncho", "tunic", "camisole", "crop top", "turtleneck", "parka", "trench"};
  static final String[] JEWEL_WORDS = {"necklace", "earrings", "earring", "bracelet", "ring", "rings", "pendant", "choker", "brooch", "anklet", "tiara", "watch", "hairpin", "hair clip", "bangle"};
  static final String[] BAG_WORDS = {"handbag", "bag", "purse", "backpack", "tote", "clutch", "satchel", "basket", "suitcase", "briefcase"};
  static final String[] HELD_WORDS = {"cup", "mug", "book", "phone", "umbrella", "flower", "flowers", "bouquet", "glass", "bottle", "camera", "fan", "ice cream", "apple",
      "coffee", "tea", "balloon", "guitar", "map", "letter", "lantern", "candle", "sword", "wand", "magazine", "tablet", "teddy bear", "cat", "puppy"};

  /** Pulsekit's own, when the groups have too few. */
  static final String[] OWN_JEWEL = {"pearl necklace", "hoop earrings", "silver bracelet", "gold pendant", "stud earrings", "charm bracelet", "choker"};
  static final String[] OWN_BAG = {"handbag", "leather backpack", "tote bag", "clutch", "crossbody bag", "straw basket"};
  static final String[] OWN_HELD = {"a cup of coffee", "a book", "a bouquet of flowers", "an umbrella", "a smartphone", "an ice cream cone", "a camera", "a glass of lemonade", "a vintage map"};
  static final String[] COLORS = {"red", "black", "white", "navy blue", "emerald green", "mustard yellow", "pastel pink", "lavender", "beige", "burgundy", "olive green", "cream",
      "charcoal gray", "sky blue", "orange", "teal", "tan", "silver", "gold", "brown", "plum", "coral", "denim blue", "ivory"};
  static final String[] COLOR_WORDS = {"red", "black", "white", "blue", "green", "yellow", "pink", "purple", "lavender", "beige", "burgundy", "olive", "cream", "gray", "grey",
      "orange", "teal", "tan", "silver", "gold", "golden", "brown", "plum", "coral", "ivory", "navy", "maroon", "turquoise", "khaki", "violet", "magenta", "denim"};

  /** The group names sorted: {clothes, jewellery, bags, things held}; a name in none of them left out. */
  @SuppressWarnings("unchecked")
  public static List<String>[] sort(Collection<String> names) {
    List<String>[] out = new List[] {new ArrayList<String>(), new ArrayList<String>(), new ArrayList<String>(), new ArrayList<String>()};
    if (names == null) return out;
    String[][] words = {WEAR_WORDS, JEWEL_WORDS, BAG_WORDS, HELD_WORDS};
    for (String n : names) {
      if (n == null || n.trim().isEmpty() || n.length() > 40) continue;
      String low = " " + n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 -]", " ") + " ";
      // (Hair, eyes, skin: hers, not her outfit; "Red hair" is no hat.)
      if (low.matches(".*\\b(hair|eyes?|skin|lips|face|freckles|tattoo|smile|unsorted|random)\\b.*")) continue;
      // Jewellery, bags and things held before clothes ("ring" is not "earrings"; "bag" before the clothes' words).
      int[] order = {1, 2, 3, 0};
      for (int k : order) {
        boolean hit = false;
        for (String w : words[k]) if (low.contains(" " + w + " ")) hit = true;
        if (hit) {
          out[k].add(n.trim());
          break;
        }
      }
    }
    return out;
  }

  /** The clothes' slots: a dress (or a top and a bottom), outerwear, shoes, an extra; by the words in a name. */
  static final String[][] SLOTS = {
      {"dress", "gown", "jumpsuit", "overalls", "suit", "uniform", "kimono", "robe", "bikini", "swimsuit"},
      {"shirt", "blouse", "top", "t-shirt", "tee", "sweater", "jumper", "hoodie", "camisole", "crop top", "turtleneck", "tunic", "corset", "vest"},
      {"skirt", "jeans", "trousers", "pants", "shorts", "leggings"},
      {"jacket", "coat", "blazer", "cardigan", "parka", "trench", "cape", "poncho"},
      {"boots", "shoes", "heels", "sneakers", "sandals", "loafers"},
      {"hat", "cap", "beanie", "beret", "scarf", "gloves", "belt", "tie", "glasses", "sunglasses", "stockings", "tights", "socks", "apron", "lingerie"}};
  static final String[][] OWN_SLOTS = {
      {"summer dress", "evening gown", "jumpsuit", "sundress", "wrap dress"},
      {"silk blouse", "wool sweater", "turtleneck", "crop top", "linen shirt"},
      {"denim jeans", "pleated skirt", "tailored trousers", "pencil skirt", "shorts"},
      {"leather jacket", "trench coat", "blazer", "cardigan", "puffer jacket"},
      {"ankle boots", "sneakers", "high heels", "sandals", "loafers"},
      {"knit beanie", "wide-brim hat", "silk scarf", "sunglasses", "beret"}};

  /** The slot of a clothes name (an index of SLOTS), -1 none. */
  static int slot(String name) {
    String low = " " + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 -]", " ") + " ";
    // (Outerwear and shoes before tops: "jacket" is not "top"; "boots" not "suit".)
    int[] order = {3, 4, 0, 2, 1, 5};
    for (int k : order) for (String w : SLOTS[k]) if (low.contains(" " + w + " ")) return k;
    return -1;
  }

  /** A random outfit's sentences from the group names (`colors`: random colours too). */
  public static String prompt(Collection<String> names, Random r, boolean colors) {
    List<String>[] got = sort(names);
    List<List<String>> slots = new ArrayList<List<String>>();
    for (int k = 0; k < SLOTS.length; k++) slots.add(new ArrayList<String>());
    for (String w : got[0]) {
      int k = slot(w);
      if (k >= 0) slots.get(k).add(w);
    }
    // (Each slot with too few of the groups': Pulsekit's own words too.)
    for (int k = 0; k < SLOTS.length; k++) if (slots.get(k).size() < 2) for (String o : OWN_SLOTS[k]) if (!slots.get(k).contains(o)) slots.get(k).add(o);
    List<String> jewel = with(got[1], OWN_JEWEL, 2), bag = with(got[2], OWN_BAG, 2), held = with(got[3], OWN_HELD, 2);
    List<String> wearing = new ArrayList<String>();
    // A dress, or a top and a bottom (the groups' own dresses more often when there are some).
    boolean dress = r.nextInt(10) < (got[0].isEmpty() ? 4 : 3 + Math.min(4, countOwn(got[0], 0)));
    if (dress) wearing.add(item(pick(slots.get(0), r), r, colors));
    else {
      wearing.add(item(pick(slots.get(1), r), r, colors));
      wearing.add(item(pick(slots.get(2), r), r, colors));
    }
    if (r.nextInt(10) < 4) wearing.add(item(pick(slots.get(3), r), r, colors));
    if (r.nextInt(10) < 7) wearing.add(item(pick(slots.get(4), r), r, colors));
    if (r.nextInt(10) < 3) wearing.add(item(pick(slots.get(5), r), r, colors && r.nextBoolean()));
    StringBuilder sb = new StringBuilder("She is wearing ");
    for (int i = 0; i < wearing.size(); i++) sb.append(i == 0 ? "" : i == wearing.size() - 1 ? " and " : ", ").append(wearing.get(i));
    if (r.nextInt(10) < 5) sb.append(", with ").append(item(pick(jewel, r), r, colors && r.nextBoolean()));
    sb.append('.');
    if (r.nextInt(10) < 5) sb.append(" She is carrying ").append(item(pick(bag, r), r, colors)).append('.');
    if (r.nextInt(10) < 5) sb.append(" She is holding ").append(item(pick(held, r), r, false)).append('.');
    return sb.toString();
  }

  static int countOwn(List<String> wear, int k) {
    int n = 0;
    for (String w : wear) if (slot(w) == k) n++;
    return n;
  }

  /** The step's or the run's prompt: `lead` (the given prompt; empty: KEEP), then the outfit. */
  public static String withLead(String lead, String outfit) {
    String l = lead == null ? "" : lead.trim();
    if (l.isEmpty()) l = KEEP;
    return l.replaceAll("[\\s.]+$", "") + ". " + outfit;
  }

  static List<String> with(List<String> found, String[] own, int least) {
    List<String> out = new ArrayList<String>(found);
    if (out.size() < least) for (String o : own) if (!out.contains(o)) out.add(o);
    return out;
  }

  static String pick(List<String> from, Random r) {
    return from.get(r.nextInt(from.size()));
  }

  /** "a red leather jacket": a colour when it has none (sometimes), "a"/"an" unless plural or given. */
  static String item(String name, Random r, boolean colors) {
    String n = name.trim();
    String low = n.toLowerCase(Locale.ROOT);
    if (low.matches("^(a|an|the|some|her)\\s.*")) return low;
    boolean hasColor = false;
    for (String c : COLOR_WORDS) if (low.matches(".*\\b" + c + "\\b.*")) hasColor = true;
    if (colors && !hasColor && r.nextInt(10) < 7) low = COLORS[r.nextInt(COLORS.length)] + " " + low;
    boolean plural = low.matches(".*(s|jeans|trousers|pants|shorts|leggings|tights|glasses|sunglasses)$") && !low.matches(".*(dress|blouse|bus|glass|ss)$");
    if (plural) return low;
    return (low.matches("^[aeiou].*") ? "an " : "a ") + low;
  }

  /** The program's group names (SogniPadd when none is given). */
  public static List<String> groupNames(PromptVault vault, String program) {
    String app = SogniSections.app(program == null || program.trim().isEmpty() ? "SogniPadd.java" : program.trim().endsWith(".java") ? program.trim() : program.trim() + ".java");
    return SogniSections.groupNames(vault.sogniSections(app));
  }

  /**
   * SogniPedit's run: Randomize outfit and Outfit groups taken off the arguments; ticked, its --prompt gets a random outfit
   * (`names`: the group names, asked for only then). What it did, or null.
   */
  public static String take(String program, List<String> argv, java.util.function.Function<String, List<String>> names) {
    if (argv == null) return null;
    boolean on = false;
    while (argv.remove(TOKEN)) on = true;
    String groups = AnswerParts.valueOf(argv, GROUPS);
    if (!on || !"SogniPedit.java".equals(program)) return null;
    List<String> n;
    try {
      n = names == null ? new ArrayList<String>() : names.apply(groups);
    } catch (Exception ex) {
      n = new ArrayList<String>();
    }
    String outfit = prompt(n, new Random(), true);
    int at = argv.indexOf("--prompt");
    if (at >= 0 && at + 1 < argv.size()) argv.set(at + 1, argv.get(at + 1).replaceAll("[\\s.]+$", "") + ". " + outfit);
    else {
      argv.add("--prompt");
      argv.add(withLead("", outfit));
    }
    return "Randomize outfit: " + outfit;
  }
}
