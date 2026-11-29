package pulsekit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A SogniChat answer's parts, by its fields: "**Section:**" headings with "* **Field:** text" bullets under
 * them. Avatar: the fields about the person (face, hair, eyes, skin, expression, clothing, accessories...);
 * Background: the fields about where they are (background, lighting, scenery, setting...). A field is
 * sorted by its own name, else by its section's heading. Text preview's Avatar editor and Background
 * editor open the part in an editor of its own.
 */
public final class AnswerParts {
  private AnswerParts() {}

  public static final String AVATAR = "Avatar editor", BACKGROUND = "Background editor";

  static final String[] AVATAR_WORDS = {"face", "facial", "hair", "hairline", "eye", "eyes", "eyebrow", "eyebrows", "eyelash", "eyelashes", "glasses", "nose", "mouth",
      "lip", "lips", "smile", "teeth", "skin", "complexion", "forehead", "cheek", "cheeks", "chin", "jaw", "jawline", "ear", "ears", "expression", "makeup", "make-up",
      "clothing", "clothes", "outfit", "garment", "garments", "dress", "shirt", "top", "jacket", "coat", "jewelry", "jewellery", "earring", "earrings", "necklace",
      "accessories", "accessory", "hat", "subject", "person", "body", "pose", "posture", "age", "gender", "neck", "shoulders", "hands", "hand", "nails", "tattoo",
      "tattoos", "beard", "physical", "features", "appearance", "head", "brows", "freckles", "build", "attire", "wardrobe"};
  static final String[] BACKGROUND_WORDS = {"background", "backdrop", "lighting", "light", "lights", "scenery", "scene", "setting", "environment", "location",
      "sky", "weather", "atmosphere", "surroundings", "landscape", "room", "interior", "exterior", "place", "mood", "ambience", "ambiance", "time", "season",
      "foreground", "props", "objects", "architecture", "nature", "colour", "color", "palette", "shadows"};

  /** "**Physical Features and Facial Details:**" (a heading line by itself). */
  static final Pattern HEADING = Pattern.compile("^\\s*\\*\\*([^*]+?):?\\*\\*:?\\s*$");
  /** "*   **Hair:** text" (a field), its name. */
  static final Pattern FIELD = Pattern.compile("^\\s*[*\\-+]\\s+\\*\\*([^*]+?):?\\*\\*:?.*$");

  /** A section about the picture itself (its overview, composition, framing): in neither part. */
  static final String[] PICTURE_WORDS = {"overview", "composition", "framing", "camera", "style", "quality", "summary", "impression", "aesthetic"};

  /** 1: avatar, 2: background, 0: neither (by the words in `name`). */
  static int kind(String name) {
    if (name == null) return 0;
    String low = " " + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z\\-]+", " ") + " ";
    for (String w : PICTURE_WORDS) if (low.contains(" " + w + " ")) return 0;
    // "**Subject:**" alone: an overview of the picture (its fields, Hair, Clothing..., are sorted by their own names).
    if (low.trim().equals("subject")) return 0;
    int a = 0, b = 0;
    for (String w : AVATAR_WORDS) if (low.contains(" " + w + " ")) a++;
    for (String w : BACKGROUND_WORDS) if (low.contains(" " + w + " ")) b++;
    return a == 0 && b == 0 ? 0 : a >= b ? 1 : 2;
  }

  /** The answer's avatar part (`avatar`) or background part: its fields with their headings, in their order; "" when there is none. */
  public static String part(String text, boolean avatar) {
    if (text == null) return "";
    int want = avatar ? 1 : 2;
    StringBuilder out = new StringBuilder();
    String heading = null;
    int headingKind = 0;
    boolean headingShown = false;
    int fieldKind = 0;
    for (String line : text.replace("\r", "").split("\n")) {
      Matcher h = HEADING.matcher(line);
      if (h.matches()) {
        heading = line;
        headingKind = kind(h.group(1));
        headingShown = false;
        fieldKind = headingKind;
        continue;
      }
      Matcher f = FIELD.matcher(line);
      if (f.matches()) {
        int k = kind(f.group(1));
        // A field of no clear kind takes its section's.
        fieldKind = k != 0 ? k : headingKind;
      } else if (line.trim().isEmpty()) {
        continue;
      }
      // (Text under a field, a sub-bullet or a paragraph, goes with the field it follows.)
      if (fieldKind != want) continue;
      if (heading != null && !headingShown) {
        if (out.length() > 0) out.append('\n');
        out.append(heading).append('\n');
        headingShown = true;
      }
      out.append(line).append('\n');
    }
    return out.toString().trim();
  }
}
