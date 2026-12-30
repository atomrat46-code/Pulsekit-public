import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Avatar_Randomizer: new avatar texts made of the properties (Hair, Eyes, Skin, Clothing...) of existing ones, each
 * property taken from an avatar text picked at random. The texts come from a program's groups (SogniPadd's: the
 * groups SogniChat's word lists filled), or from a folder of text files.
 *
 * Usage: java Avatar_Randomizer [--mode <framing group|random>] [--camera_direction <front|left|right|behind|pov|pov front|pov front below|random>] [--camera_height <eye level|waist level|above|below|random>] [--camera_zoom <wide|normal|close|very close|face portrait|tight|telephoto|random>] [--camera_pov] [--posture <posture|random|custom:text|custom-random>] [--sogni_writes] [--film_script] [--film_config <role|length|note|look|bg|framing|nozoom|nsfw|camera direction|camera height|posture|lighting|same action|shots|add on|add text|camera movement|auto video|video program|add1 on|add1|add2 on|add2|camera direction 2|camera movement 2|no speech|mood|intensity|camera height 2|zoom|zoom 2|her line on|her line|co-actor line on|co-actor line|last frame>] [--sogni_prompt <text>] [--sogni_seeds] [--sogni_add_after] [--sogni_add_after_what <both|action|extra>] [--blend_other] [--blend_file <picture or video>] [--blend_mix <light|even|strong>] [--render_character] [--sogni_age 19-50] [--sogni_ethnicity <mix|sogni|name>] [--pk_chooses] [--hair_mix <weights>] [--hair_length <random|sogni|length>] [--hair_style <random|sogni|style>] [--pk_face] [--makeup <sogni|random|style>] [--expression <sogni|random|custom|expression>] [--expression_text <text>] [--art_style <realistic|random|style>] [--style_nsfw] [--trait_groups] [--woman_role] [--roles <roles>] [--avoid_list] [--avoid_items <definitions>] [--random_glasses] [--glasses_chance 25] [--sunglasses] [--sogni_action] [--sogni_activity <activity>] [--sogni_company <alone|with someone>] [--sogni_scene] [--sogni_setting <indoors|outdoors>] [--sogni_area <city|countryside>] [--sogni_place <place>] [--from_program SogniPadd] [--pool 2000] [--groups <names>] [--exclude_groups <names>] [--text_dir <folder>] [--text_zip <file>] [--use_additional_text] [--additional_text <text>] [--use_additional_text2] [--additional_text2 <text>] [--use_additional_text3] [--additional_text3 <text>] [--additional_random] [--sections <names>] [--count 10] [--max_chars 2500] [--every_section] [--until_stop] [--pause 0] [--outdir <folder>] [--image_outdir <folder>] [--to_program Avatar_Randomizer] [--to_group <group>] [--no_group] [--to_avatar_db] [--auto_render] [--render_program SogniPadd] [--autosend_image] [--secondary_autosend] [--stop_at_usage 95] [--want <terms>] [--avoid <terms>] [--character_model] [--variety] [--mixed_faces] [--distinct_faces] [--random_ethnicity] [--ethnicity_mix <weights>] [--fit_ethnicity] [--random_actions] [--action_groups <names>] [--custom_action] [--custom_actions <spec>] [--action_first] [--random_backgrounds] [--background_groups <names>] [--seed N]
 *
 *   --mode M              the framing: a group of Pulsekit's Framing table (Full body, Portrait, your own; empty: Full body;
 *                         "random": any group's, each avatar), a text of it picked: the avatar's first section (Framing) and
 *                         Sogni writes them's request. Outside Pulsekit: full body or portrait as built in.
 *   --camera_direction D  where the camera is around her: front, three-quarter left/right, left/right side, behind, over
 *                         the shoulder, or random (each avatar); empty: not said. In the Framing section and the request.
 *   --camera_height H     the camera's height: eye level, waist level, above (high angle), below (low angle), overhead,
 *                         ground level, or random; empty: not said.
 *   --posture P           her posture or pose: one of POSTURES, "random" (one of them each avatar) or "custom:" and a text of
 *                         one's own; in the Framing section and Sogni writes them's request. Empty: not said.
 *   --camera_pov          POV: the picture as seen through the viewer's eyes, she looks into the camera.
 *   --film_script         with --sogni_writes: Sogni also writes a short video scene script for each character, last, under its
 *                         own heading (Pulsekit keeps it in its Film script table, a group by role, not in the avatar).
 *   --film_config R|L|N|A|B|F|Z|X|D|H|P|I|S|C|T|U|M|V|W|... the script's role (random, professional, semiprofessional, amateur, pov), its length (10s, 30s,
 *                         1min), a note of one's own, "on": Pulsekit keeps a version with her appearance too, and "on": the
 *                         background picked (Background type) named in the script's note, F: the video's default framing
 *                         (e.g. Full body; restored after any zoom in), "on": no zooming outside that framing, and "on": an NSFW
 *                         (adult) project, and the video's camera direction and height (as --camera_direction and
 *                         --camera_height; empty: not said), her posture in it (as --posture, or "same": the picture's), its lighting
 *                         (daylight, golden hour, studio, low-key, high-key, candlelight, neon, night, backlit, overcast, random),
 *                         "on": the same action as the picture's (its Action section), the shot
 *                         count (1 to 6, empty: 1), Custom additional text (on, the text: Pulsekit puts it after the script), and
 *                         the camera's movement (static, push in, pull out, pan left/right, tilt up/down, tracking, orbit,
 *                         handheld, crane up/down, random), then "on" and a program (Pulsekit sends each picture
 *                         Auto render makes and its script to it: SogniVideo.java, Sogni_RTV.java), then Custom
 *                         additional text 1 and 2 (on, the text each: put after the script by Pulsekit when Custom action
 *                         text 1 or 2 was used in its avatar), then the camera's direction and movement from halfway
 *                         through (as camera direction and movement; empty: not said), "on": no speech (only other sounds), and the scene's mood and intensity
 *                         (a word of their lists, random, or "custom:" and a text of one's own).
 *   --sogni_writes        Sogni writes each character instead: a request for each (the prompt below, a random number of its
 *                         own, Custom action and the additional text; with --sogni_seeds her seeds too); in Pulsekit SogniChat then asks Sogni each in one run and its answers are sorted as
 *                         SogniChat's are (its Params: model, word lists, groups, Avatars tab). No groups are read.
 *   --sogni_prompt T      that request's prompt (empty: a completely random woman, precisely, under three headings: Character,
 *                         Action and Background, the background without her).
 *   --sogni_age A-B       each character's age, picked evenly between A and B (default 19-50; 18 at the least).
 *   --sogni_ethnicity E   her ethnicity: empty, at random from Ethnicity mix (Random ethnicity's weights, else each of the
 *                         list as likely); "sogni": Sogni's own choice (nine in ten were Asian); else the one named.
 *   --pk_chooses          Pulsekit chooses ethnicity and hair colour: both picked here for each character (the ethnicity as
 *                         --sogni_ethnicity says, or from Ethnicity mix when it says Sogni chooses; the hair colour from
 *                         --hair_mix, with Fit ethnicity only dark colours for an ethnicity other than White European or
 *                         Nordic) and given to Sogni in the request.
 *   --hair_mix W          the hair colours' weights, "red 3; blonde 2; black" (empty: each of HAIR_COLOURS as likely).
 *                         With --pk_chooses her hair's length and style are picked too (HAIR_LENGTHS, HAIR_STYLES), and
 *                         her body type (BODY_TYPES).
 *   --hair_length L       her hair's length with --pk_chooses: empty or "random" (one that goes with the style), "sogni"
 *                         (not said), or one of HAIR_LENGTHS.
 *   --hair_style S        her hairstyle likewise: empty or "random", "sogni", or one of HAIR_STYLES ("wavy", "in a bob").
 *   --expression E        her facial expression and emotion: empty or "sogni" (not said), "random", "custom" (--expression_text's
 *                         own words), or one of EXPRESSION_KEYS: told to Sogni, and a trait group.
 *   --expression_text T   Custom expression's words.
 *   --makeup M            her makeup: empty or "sogni" (not said), "random", or one of MAKEUP_KEYS (none, natural, light,
 *                         dewy, matte, bronzed, softglam, redlip, winged, smoky, pinup, kbeauty, goth, festival,
 *                         editorial, bold, fullglam): told to Sogni, and a trait group.
 *   --style_nsfw          in Pulsekit: an avatar with an art style rendered with Dark Beast Krea 2 (NSFW); without it, Qwen Image.
 *   --art_style S         her picture's style: realistic (not said), random, or one of ART_STYLES (cartoon, comic, anime,
 *                         manga, chibi, 3d, cel, watercolor, oil, pixel, popart, sketch): Sogni writes her for it, and
 *                         the avatar's text starts with a Style section (the render follows a prompt's start most).
 *   --trait_groups        each avatar Sogni writes also into a group of each trait picked here (its art style, ethnicity,
 *                         hair colour, hairstyle, body type, glasses): "Anime", "Nordic", "Red hair", "Messy bun", "Curvy",
 *                         "Glasses" in --to_program's groups (Pulsekit puts them there, from the .after).
 *   --woman_role          each character one of --roles' ticked roles ("Profession=Nurse; !Fantasy role=Elf": "!" left out;
 *                         empty: ROLE_READY), which shapes her appearance, clothing, what she holds, the scene and the place.
 *   --avoid_list          Sogni told to avoid what --avoid_items lists (";" between them; empty: AVOID_READY), and to make
 *                         people with natural postures, anatomy and genitalia (the film script's request too).
 *   --random_glasses      some characters wear glasses (--glasses_chance in a hundred, 25 when not said): a pair picked from
 *                         GLASSES (and SUNGLASSES too with --sunglasses), told to Sogni.
 *   --pk_face             Pulsekit chooses her face: a random face (its shape, eyes, nose, lips, brows, cheekbones, jaw and
 *                         one more feature) given to Sogni, which writes her body, clothing and the rest itself.
 *   --sogni_action        Action type: what she does picked here: --sogni_activity (eating, drinking coffee, reading a book,
 *                         singing, playing cards, playing chess, a ball game, enjoying the sun, watching TV...; empty: at
 *                         random) and --sogni_company (alone, with someone; empty: either at random).
 *   --sogni_scene         Background type: each character's place picked here (--sogni_place, else at random among the
 *                         places that fit --sogni_setting indoors or outdoors and --sogni_area city or countryside).
 *   --sogni_place P       forest, meadow, sea, lake, river, mountains, city center, shopping mall, museum, hotel room,
 *                         living room, bedroom... ("nature": a forest, meadow, sea, beach, lake, river, mountains or field; empty: at random).
 *   --sogni_add_after     Custom action and the additional text not in the request: added to Sogni's answer once it is back
 *                         (the custom action at the end of its Action section, the additional text last).
 *   --blend_other         blend with another: Pulsekit attaches --blend_file (a picture, or a video's first frame) to each
 *                         request; Sogni looks at the person in it and blends her with the character asked for
 *                         (--blend_mix: light, even or strong, how much of the pictured person).
 *   --render_character    Pulsekit renders each avatar's character (its Character section alone; a blended one's blended
 *                         character) too, after the avatar (with Auto render).
 *   --sogni_add_after_what  which of them Add after keeps out of the request: both (default), action (Custom action only)
 *                         or extra (Additional text only); the other is in the request.
 *   --sogni_seeds         each request with seeds of its own too (an ethnicity, Distinct faces' face, a place, an action);
 *                         without it Sogni chooses everything (new words for the word lists), only Custom action and the
 *                         additional text added.
 *   --random_actions      each avatar gets a random action (what she does, her pose) from the Action table
 *   --action_groups       the Action table's groups its actions come from ("Standing; Sitting"; "!Oral sex" leaves one out; empty: all)
 *   --custom_action       one or two texts of your own with each avatar's action (--custom_actions says them).
 *   --custom_actions S    "end|random|She smiles.|She waves.": where they go (beginning: before the random action, end:
 *                         after it; no random action: they are the action), random (one of the two at random),
 *                         alternate (text 1, text 2, text 1...: as many of each) or both,
 *                         then the two texts (the second may be empty), then on or off for each (off: not used),
 *                         then a base text and on or off for each text (on: the base text written before it).
 *   --action_first        the action written early: after her face's sections (face, eyes, hair, skin...), before the
 *                         others (the render follows a prompt's start most: her face and the pose both kept, the
 *                         background after); else after all her sections.
 *   --random_backgrounds  each avatar gets a random background (a place, its light) from the Background table
 *   --background_groups   the Background table's groups its backgrounds come from ("Beach; Bedroom"; "!Plain background" leaves one out; empty: all)
 *                         (SogniChat's Process actions fills it; empty: said so, avatars made without).
 *   --from_program P      the program whose groups the avatar texts come from (default SogniPadd).
 *   --pool N              at most N of the groups' answers drawn from, picked at random (default 2000; 0: all): a big
 *                         program's tens of thousands took minutes to read before the first avatar.
 *   --groups <names>      only these groups, separated by ";" (empty: every group).
 *   --exclude_groups      groups left out (default: Chat nassut, Uudet, Random, Random avatars: big unsorted ones; Unsorted
 *                         backgrounds: rooms with no one in them).
 *   --text_dir <folder>  a folder of avatar text files instead (outside Pulsekit: the only source).
 *   --text_zip <file>    a zip of groups instead (Program Section Collections' Extract all, "All groups in one zip"):
 *                         a folder for each group; --groups and --exclude_groups pick among them.
 *   --sections <names>    the properties used, separated by ";" (empty: every one the texts have, each as often as they have it);
 *                         "!name": that one left out completely.
 *   --count N             how many avatars are made (default 10).
 *   --max_chars N         each avatar at most N characters long (default 2500; 0: no limit): the render's prompt (Dark Beast
 *                         Krea 2 takes 6,000 at most); a section with no text that fits is left out of that avatar.
 *   --use_additional_text the additional text used (without it: kept in Params, not written).
 *   --additional_text T   written last in each avatar, after the random sections (its length kept within --max_chars).
 *   --use_additional_text2, --additional_text2 T   a second additional text, after the first when both are used.
 *   --use_additional_text3, --additional_text3 T   a third, after the others.
 *   --additional_random   two or three used: any one of them, any two or all of them picked at random for each avatar (in their order).
 *   --every_section       every section picked in each avatar (else each as often as the texts have it: Glasses
 *                         in about one avatar in seven when one text in seven has glasses).
 *   --until_stop          made until Stop is pressed (Pulsekit's Stop), not a count.
 *   --pause S             seconds between avatars (default 0; 2 with --until_stop).
 *   --outdir <folder>     where the avatar text files go (Download's subfolder in Pulsekit).
 *   --image_outdir <f>    where Auto render's pictures go.
 *   --to_program P        the program whose group gets each avatar (default Avatar_Randomizer).
 *   --to_group G          that group (default Random avatars).
 *   --no_group            no group: the text files only.
 *   --to_avatar_db        in Pulsekit: each avatar into the Avatar editor's database too (with --auto_render, its
 *                         picture's thumbnail once rendered, linked to the picture; the thumbnail stays if the picture goes).
 *   --auto_render         each avatar rendered (by --render_program, default SogniPadd) when the run is over.
 *   --autosend_image      in Pulsekit: each rendered picture sent on to the program and prompt in its Configure.
 *   --secondary_autosend  in Pulsekit: those pictures sent on again (its own Configure).
 *   --stop_at_usage P     in Pulsekit: Sogni's fair-use usage read before each render, autosend and chain run;
 *                         at P% or over (or fast rendering paused) the batch stops, and what comes after it.
 *   --want <terms>        general parameters, separated by ";" ("red hair; 1950s; formal"): each avatar has every one of
 *                         them, a section whose text has all of a term's words taken for it first.
 *   --avoid <terms>       section texts with any of these (separated by ";") never used.
 *   --character_model     the sections picked to fit together: a section's text that shares more words with what the
 *                         avatar has already (a vintage dress with victory rolls) more likely, drawn from every text.
 *   --mixed_faces         the face's sections (face, eyes, nose, lips, hair, skin) from different answers too; without it, each avatar's
 *                         face from one answer, a different one for each avatar (mixed, the render model filled in the same face).
 *   --distinct_faces      each avatar gets a random face of her own first (age, face shape, eyes, nose, lips, brows,
 *                         cheekbones, jaw, one more feature such as a high forehead): the answers' faces are alike ("oval face,
 *                         full lips") and the render model filled them with its usual face.
 *   --random_ethnicity    each avatar whose face does not name one gets a random ethnicity (East Asian, South Asian,
 *                         Black, Latina, White European...: the Ethnicity word list's groups, each as likely), in her
 *                         Distinct face line or a line of its own.
 *   --ethnicity_mix W     how likely each one is: "White European 5; Nordic 2; East Asian 1" (a name and a weight, ";" or ","
 *                         between; a name without one: 1; 0 leaves one out; names not on the list are used as written).
 *                         Empty: every ethnicity of the list, each as likely.
 *   --fit_ethnicity       with a random ethnicity other than White European or Nordic: her face's sections fitted to it
 *                         (her skin's section left out, light hair and eye colours made dark): the answer's
 *                         "pale skin, blonde hair, blue eyes" made the render's face Caucasian whatever the ethnicity.
 *   --variety             a section's text used already in this run less likely: fewer look-alike avatars.
 *   --seed N              the same avatars again with the same texts.
 */
public final class Avatar_Randomizer {
  private Avatar_Randomizer() {}

  static final String USAGE = "Usage: java Avatar_Randomizer [--from_program SogniPadd] [--pool 2000] [--groups <names>] [--exclude_groups <names>] [--text_dir <folder>] [--text_zip <file>] [--use_additional_text] [--additional_text <text>] [--use_additional_text2] [--additional_text2 <text>] [--use_additional_text3] [--additional_text3 <text>] [--additional_random] [--sections <names>] [--count 10] [--max_chars 2500] [--every_section] [--until_stop] [--pause 0] [--outdir <folder>] [--image_outdir <folder>] [--to_program Avatar_Randomizer] [--to_group <group>] [--no_group] [--to_avatar_db] [--auto_render] [--render_program SogniPadd] [--autosend_image] [--secondary_autosend] [--stop_at_usage 95] [--want <terms>] [--avoid <terms>] [--character_model] [--variety] [--mixed_faces] [--seed N]";
  static final String TITLE = "Randomized character";

  public static void main(String[] args) throws Exception {
    int code = run(args);
    if (code != 0 && System.getProperty("pulsekit.work") == null) System.exit(code);
  }

  static String arg(String[] a, String key, String def) {
    for (int i = 0; i + 1 < a.length; i++) if (a[i].equals(key)) return a[i + 1];
    return def;
  }

  static boolean has(String[] a, String key) {
    for (String s : a) if (s.equals(key)) return true;
    return false;
  }

  static List<String> list(String s) {
    List<String> out = new ArrayList<String>();
    if (s == null) return out;
    for (String n : s.split("[;,\\n]")) if (n.trim().length() > 0) out.add(n.trim());
    return out;
  }

  /** A folder picked on the phone (content://.../tree/primary%3AAvatars): its path on the phone's storage. */
  static String localPath(String dir) {
    if (!dir.startsWith("content:")) return dir;
    int t = dir.indexOf("/tree/");
    if (t < 0) return dir;
    String id = dir.substring(t + 6);
    int doc = id.indexOf("/document/");
    if (doc >= 0) id = id.substring(doc + 10);
    try {
      id = java.net.URLDecoder.decode(id.replace("+", "%2B"), "UTF-8");
    } catch (Exception ex) {
      return dir;
    }
    int colon = id.indexOf(':');
    if (colon < 0) return dir;
    String vol = id.substring(0, colon), rest = id.substring(colon + 1);
    return ("primary".equalsIgnoreCase(vol) ? "/storage/emulated/0" : "/storage/" + vol) + (rest.isEmpty() ? "" : "/" + rest);
  }

  // ---- Pulsekit (by reflection: nothing but the JDK needed) ----

  /** The groups left out by default: big unsorted ones, the randomizer's own, and Unsorted backgrounds (rooms, no one in them). */
  static final String EXCLUDED = "Chat nassut; Uudet; Random; Random avatars; Unsorted backgrounds";

  static Class<?> groups() {
    try {
      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      if (cl == null) cl = Avatar_Randomizer.class.getClassLoader();
      Class<?> c = Class.forName("pulsekit.AvatarGroups", true, cl);
      return c.getField("vault").get(null) == null ? null : c;
    } catch (Throwable notInApp) {
      return null;
    }
  }

  @SuppressWarnings("unchecked")
  static List<String> call(Class<?> c, String name, Object... args) throws Exception {
    Class<?>[] types = new Class<?>[args.length];
    for (int i = 0; i < args.length; i++) types[i] = String.class;
    Method m = c.getMethod(name, types);
    try {
      return (List<String>) m.invoke(null, args);
    } catch (java.lang.reflect.InvocationTargetException ex) {
      Throwable t = ex.getCause() == null ? ex : ex.getCause();
      throw t instanceof Exception ? (Exception) t : new Exception(t.toString());
    }
  }

  // ---- The properties ----

  static final Pattern HEADING = Pattern.compile("^\\s*(?:[*\\-+]\\s+)?\\*\\*([^*]+?):?\\*\\*:?\\s*$");
  static final Pattern FIELD = Pattern.compile("^\\s*[*\\-+]\\s+\\*\\*([^*]+?):?\\*\\*:?\\s*(.*)$");

  /** Names for one section ("Attire", "Outfit": Clothing): their texts in one list, the name the most common one's. */
  static final String[][] SAME_NAME = {{"Clothing", "attire", "outfit", "clothes", "clothing", "garment", "garments", "wardrobe", "apparel", "dress", "top", "shirt", "blouse"},
      {"Jewelry", "jewelry", "jewellery"}, {"Earrings", "earring", "earrings"}, {"Necklace", "necklace", "necklaces"}, {"Glasses", "glasses", "eyeglasses", "eyewear", "spectacles"},
      {"Lips", "lip", "lips"}, {"Eyebrows", "eyebrow", "eyebrows", "brows"}, {"Eyelashes", "eyelash", "eyelashes", "lashes"}, {"Hair", "hair", "hairstyle", "hair style", "hairdo"},
      {"Skin", "skin", "complexion", "skin tone"}, {"Makeup", "makeup", "make-up", "make up"}, {"Headwear", "headwear", "hat", "hats", "headpiece"}};

  /** A property's name as shown, its other names one ("eye color" and "Eye Color:" are "Eye color"; "Attire" is Clothing). */
  static String key(String label) {
    String k = label == null ? "" : label.replaceAll("[:*]+", " ").replaceAll("\\s+", " ").trim();
    if (k.isEmpty()) return k;
    k = k.toLowerCase(Locale.ROOT);
    for (String[] g : SAME_NAME) for (int i = 1; i < g.length; i++) if (g[i].equals(k)) return g[0];
    return Character.toUpperCase(k.charAt(0)) + k.substring(1);
  }

  /** A text on one line (a group's export): its lines back, at each "* **Field:**" and each "**Heading:**". */
  static String unflatten(String text) {
    String t = text.replace("\r", "");
    t = t.replaceAll("[ \\t]+([*\\-+][ \\t]+\\*\\*[^*\\n]{1,80}?(?::\\*\\*|\\*\\*:))", "\n$1");
    t = t.replaceAll("(?<=[.!?\"\u201d)])[ \\t]+(\\*\\*[^*\\n]{1,80}?(?::\\*\\*|\\*\\*:?))", "\n$1");
    // A heading with its text after it on the line: the heading a line of its own.
    t = t.replaceAll("(?m)^(\\s*\\*\\*[^*\\n]{1,80}?(?::\\*\\*|\\*\\*:))[ \\t]+(?=\\S)", "$1\n");
    // "**Clothing** **Clothing and Accessories:** *   She...": headings one after another, each a line of its own.
    t = t.replaceAll("(\\*\\*[^*\\n]{1,60}\\*\\*:?)[ \\t]+(?=\\*\\*[^*\\n]{1,60}(?::\\*\\*|\\*\\*))", "$1\n");
    t = t.replaceAll("(?m)^(\\s*\\*\\*[^*\\n]{1,60}(?::\\*\\*|\\*\\*:?))[ \\t]+(?=[*\\-+][ \\t]+\\S)", "$1\n");
    // "**Hair** She has...": a heading with no colon and its text on the line too: the heading a line of its own.
    t = t.replaceAll("(?m)^(\\s*\\*\\*[^*\\n:]{1,60}\\*\\*)[ \\t]+(?=[A-Z\"\u201c(])", "$1\n");
    return t;
  }

  /** A text's properties: each field ("* **Hair:** ...", and the lines under it), and a heading's own sentences. */
  static Map<String, String> properties(String text) {
    Map<String, String> out = new LinkedHashMap<String, String>();
    String name = null;
    StringBuilder body = new StringBuilder();
    for (String line : unflatten(text).split("\n")) {
      Matcher f = FIELD.matcher(line), h = HEADING.matcher(line);
      if (f.matches() || h.matches()) {
        put(out, name, body);
        name = f.matches() ? f.group(1) : h.group(1);
        body.setLength(0);
        if (f.matches() && f.group(2).trim().length() > 0) body.append(f.group(2).trim());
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
    // (The avatar's own title, an earlier Randomized character's, is not a property.)
    if (k.equalsIgnoreCase(TITLE) || out.containsKey(k)) return;
    out.put(k, b);
  }

  /** Words that name the same part ("top" is clothing): a part written once. */
  static final String[][] SAME = {{"subject", "subjects", "woman", "women", "figure", "person", "foreground", "character", "girl", "lady", "pose", "posture", "position", "stance", "body"}, {"clothing", "clothes", "top", "shirt", "blouse", "dress", "outfit", "attire", "garment", "garments", "sweater", "jacket", "wear"},
      {"jewelry", "jewellery", "necklace", "earrings", "earring", "bracelet", "choker", "pendant", "accessories", "accessory"}, {"face", "facial"},
      {"skin", "complexion"}, {"hair", "hairstyle"}, {"eyebrows", "eyebrow", "brows"}, {"eyelashes", "eyelash", "lashes"}, {"lips", "lip"}, {"glasses", "eyeglasses", "eyewear"}};

  /** A small part's words in a text: a section of it left out when the avatar's text has them already (Eyes that say her eyebrows: no Eyebrows). */
  static final String[][] MENTIONED = {{"eyebrows", "\\b(?:eyebrows?|brows)\\b"}, {"eyelashes", "\\b(?:eyelash(?:es)?|lashes)\\b"}, {"lips", "\\b(?:lips?|lipstick)\\b"},
      {"jewelry", "\\b(?:earrings?|necklaces?|bracelets?|pendants?|chokers?|jewell?ery)\\b"}, {"glasses", "\\b(?:glasses|eyeglasses|spectacles|sunglasses)\\b"},
      {"makeup", "\\b(?:makeup|make-up|eyeliner|mascara|eyeshadow|lipstick)\\b"}, {"nose", "\\bnose\\b"}, {"ears", "\\bears?\\b"}};

  /**
   * The parts a section's text tells, whatever its name ("The woman: ... shoulder-length brown hair ... standing completely nude"
   * tells hair, pose and clothing): two sections telling one part were two people in one prompt (Sogni said the lines contradict).
   */
  static final String[][] TELLS = {{"hair", "\\b(?:hair|hairstyle|ponytail|braids?|bangs|curls)\\b"}, {"eyes", "\\b(?:eyes|irises)\\b"},
      {"eyebrows", "\\b(?:eyebrows?|brows)\\b"}, {"eyelashes", "\\b(?:eyelash(?:es)?|lashes)\\b"}, {"lips", "\\b(?:lips|lipstick)\\b"},
      {"jewelry", "\\b(?:earrings?|necklaces?|bracelets?|pendants?|chokers?|jewell?ery|hoops?)\\b"}, {"glasses", "\\b(?:glasses|eyeglasses|spectacles|sunglasses)\\b"},
      {"clothing", "\\b(?:nude|naked|topless|undressed|clothing|clothes|clothed|outfit|dress|dressed|shirt|t-shirt|blouse|jacket|sweater|hoodie|coat|skirt|jeans|pants|trousers|shorts|bikini|swimsuit|lingerie|bra|underwear|leggings|uniform)\\b"},
      {"subject", "\\b(?:facing|standing|stands|sitting|sits|seated|kneeling|lying|leaning|posing|posed|pose|posture|looking (?:at|down|up|away|toward|towards|over|into|directly))\\b"}};
  static final Pattern[] TELLS_P = new Pattern[TELLS.length];
  static {
    for (int i = 0; i < TELLS.length; i++) TELLS_P[i] = Pattern.compile("(?i)" + TELLS[i][1]);
  }

  /** A section's parts: its name's and those its text tells. */
  static Set<String> tells(String key, String text) {
    Set<String> out = parts(key);
    for (int i = 0; i < TELLS.length; i++) if (text != null && TELLS_P[i].matcher(text).find()) out.add(TELLS[i][0]);
    return out;
  }

  static boolean meets(Set<String> a, Set<String> b) {
    for (String x : a) if (b.contains(x)) return true;
    return false;
  }

  /** Whether a section's small part is in the avatar's text already. */
  static boolean mentioned(Set<String> parts, CharSequence written) {
    for (String[] m : MENTIONED) if (parts.contains(m[0]) && Pattern.compile("(?i)" + m[1]).matcher(written).find()) return true;
    return false;
  }
  static final Set<String> FILLER = new HashSet<String>(java.util.Arrays.asList("and", "of", "the", "her", "details", "features", "detail", "other", "overall", "head"));

  static Set<String> parts(String property) {
    Set<String> out = new HashSet<String>();
    for (String w : property.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
      if (w.isEmpty() || FILLER.contains(w)) continue;
      String part = w;
      for (String[] g : SAME) for (String x : g) if (x.equals(w)) part = g[0];
      out.add(part);
    }
    return out;
  }

  /** One avatar: each property from a text that has it, picked at random (a part written once). */
  static String make(List<Map<String, String>> texts, List<String> chosen, Map<String, List<Integer>> having, Random random) {
    return make(texts, chosen, having, random, 0);
  }

  /**
   * As above, the whole at most `maxChars` long (0: no limit): a property's text picked at random among those that still fit
   * (a model takes so long a prompt only: Dark Beast Krea 2 6,000 characters); a property none of whose texts fits, left out.
   */
  static String make(List<Map<String, String>> texts, List<String> chosen, Map<String, List<Integer>> having, Random random, int maxChars) {
    return make(texts, chosen, having, random, maxChars, false, null);
  }

  /**
   * As above. `always`: every section picked is in each avatar; else a section is in as often as the texts have it, against the
   * most common one picked (Hair in all; Glasses in one avatar in seven when one text in seven with Hair has glasses). `used`:
   * the texts drawn from, added.
   */
  static String make(List<Map<String, String>> texts, List<String> chosen, Map<String, List<Integer>> having, Random random, int maxChars, boolean always, Set<Integer> used) {
    StringBuilder sb = new StringBuilder("**").append(TITLE).append("**\n");
    Set<String> written = new HashSet<String>();
    int n = 0;
    int most = 1;
    for (String k : chosen) if (having.get(k) != null) most = Math.max(most, having.get(k).size());
    // The character's words so far (Character model: the next section's text that shares them more likely).
    Set<String> soFar = new HashSet<String>();
    // The texts this avatar has sections of so far.
    Set<Integer> here = new HashSet<Integer>();
    // General parameters: for each, a section whose text has it, decided first (the others then fit with it).
    Map<String, Integer> anchored = new LinkedHashMap<String, Integer>();
    Set<String> anchoredParts = new HashSet<String>();
    int reserved = 0;
    for (String term : WANT) {
      boolean has = false;
      for (Map.Entry<String, Integer> e : anchored.entrySet()) has |= matches(texts.get(e.getValue()).get(e.getKey()), term);
      if (has) continue;
      List<String> keys = new ArrayList<String>();
      List<Integer> froms = new ArrayList<Integer>();
      for (String k : chosen) {
        if (anchored.containsKey(k) || having.get(k) == null) continue;
        boolean twice = false;
        for (String p : parts(k)) twice |= anchoredParts.contains(p);
        if (twice) continue;
        for (Integer i : having.get(k)) {
          String t = texts.get(i).get(k);
          if (!matches(t, term) || maxChars > 0 && reserved + t.length() + k.length() + 12 > maxChars - sb.length()) continue;
          keys.add(k);
          froms.add(i);
        }
      }
      if (keys.isEmpty()) continue;
      List<Double> w = new ArrayList<Double>();
      for (int j = 0; j < keys.size(); j++) w.add(weight(keys.get(j), texts.get(froms.get(j)).get(keys.get(j)), soFar));
      int j = pick(w, random);
      anchored.put(keys.get(j), froms.get(j));
      anchoredParts.addAll(parts(keys.get(j)));
      String t = texts.get(froms.get(j)).get(keys.get(j));
      reserved += t.length() + keys.get(j).length() + 12;
      soFar.addAll(words(t));
    }
    here.addAll(anchored.values());
    // One face: her face's sections all from one answer (a different one each avatar), the others mixed.
    int face = ONE_FACE ? faceSource(texts, chosen, random) : -1;
    // Her face's parts (and those its sections tell): no other section tells them again (another woman's hair, a second pair of earrings).
    Set<String> faceParts = new HashSet<String>();
    if (face >= 0) {
      here.add(face);
      soFar.addAll(words(String.valueOf(texts.get(face).values())));
      for (String k : chosen) if (isFace(k) && !anchored.containsKey(k) && texts.get(face).get(k) != null) faceParts.addAll(tells(k, texts.get(face).get(k)));
    }
    // The anchored sections' told parts too.
    Set<String> anchoredTells = new HashSet<String>();
    for (Map.Entry<String, Integer> e : anchored.entrySet()) anchoredTells.addAll(tells(e.getKey(), texts.get(e.getValue()).get(e.getKey())));
    for (String k : chosen) {
      List<Integer> have = having.get(k);
      if (have == null || have.isEmpty()) continue;
      if (face >= 0 && isFace(k) && !anchored.containsKey(k)) {
        // (Its face's answer has it: from there, always; it has not: none, no other answer's face mixed in.)
        String line = texts.get(face).get(k);
        if (line == null) continue;
        Set<String> ps = parts(k);
        boolean twice = false;
        for (String p : ps) twice |= written.contains(p);
        if (twice || maxChars > 0 && reserved + sb.length() + line.length() + k.length() + 12 > maxChars) continue;
        if (used != null) used.add(face);
        written.addAll(ps);
        String u = k + "\n" + line;
        USES.put(u, USES.containsKey(u) ? USES.get(u) + 1 : 1);
        sb.append("*   **").append(k).append(":** ").append(line).append('\n');
        n++;
        continue;
      }
      Integer from = anchored.get(k);
      if (from != null) reserved -= texts.get(from).get(k).length() + k.length() + 12;
      // (As often as the texts have it, against the most common section picked: texts name a part in many ways, so that one is in all.)
      if (from == null && !always && random.nextInt(most) >= have.size()) continue;
      Set<String> ps = parts(k);
      boolean twice = false;
      for (String p : ps) twice |= written.contains(p) || from == null && anchoredParts.contains(p);
      // (A small part the avatar's text tells already: "Eyes" with her eyebrows, no Eyebrows; Accessories' earrings, no Jewelry.)
      if (twice || from == null && n > 0 && mentioned(ps, sb)) continue;
      if (from == null) {
        int room = maxChars <= 0 ? Integer.MAX_VALUE : maxChars - reserved - sb.length() - ("*   **" + k + ":** \n").length();
        List<Integer> fit = new ArrayList<Integer>();
        List<Double> w = new ArrayList<Double>();
        for (Integer i : have) {
          String t = texts.get(i).get(k);
          if (t.length() > room) continue;
          // (A text telling a part written already, her face's or an anchored one's: another person's, left out.)
          Set<String> told = tells(k, t);
          if (meets(told, written) || meets(told, faceParts) || meets(told, anchoredTells)) continue;
          fit.add(i);
          // (A text this avatar has a section of already: its other sections share its words most, so the character model
          // would rebuild that one answer, the same face each time. Much less likely instead: the avatar mixes answers.)
          w.add(weight(k, t, soFar) * (here.contains(i) ? 0.1 : 1));
        }
        if (!fit.isEmpty()) from = fit.get(pick(w, random));
      }
      if (from == null) continue;
      here.add(from);
      String line = texts.get(from).get(k);
      if (used != null) used.add(from);
      written.addAll(ps);
      written.addAll(tells(k, line));
      soFar.addAll(words(line));
      String u = k + "\n" + line;
      USES.put(u, USES.containsKey(u) ? USES.get(u) + 1 : 1);
      sb.append("*   **").append(k).append(":** ").append(line).append('\n');
      n++;
    }
    return n == 0 ? null : sb.toString().trim() + "\n";
  }

  // ---- Character model ----

  /** General parameters (--want), each avatar has them. */
  static final List<String> WANT = new ArrayList<String>();
  /** --character_model, --variety. */
  static boolean COHERENT, VARIETY;
  /**
   * One face (unless --mixed_faces): each avatar's face, hair, skin and look from one answer, a different one for each avatar
   * of the run. Mixed from many answers, a face had a detail or two (eyes from one, a nose from another) and the render model
   * filled in the rest with its own face: the same two faces in every avatar.
   */
  static boolean ONE_FACE = true;
  static final Set<Integer> FACES = new HashSet<Integer>();
  static final Set<String> FACE_WORDS = new HashSet<String>(java.util.Arrays.asList("face", "facial", "features", "eyes", "eye", "nose", "lips", "lip", "mouth",
      "eyebrows", "eyebrow", "brows", "skin", "complexion", "hair", "hairstyle", "appearance", "cheeks", "cheek", "chin", "jaw", "jawline", "forehead",
      "freckles", "age", "ethnicity", "head", "teeth", "makeup"));
  /** The texts' face section counts (made once for a run's texts). */
  static int[] FACE_N;
  static List<Map<String, String>> FACE_OF;

  /**
   * Action first: the title, her face's sections (isFace), the action, then her other sections. (The action at the very
   * start pushed the face down the prompt: the render model filled in its own face, the same in many.)
   */
  static String faceThenAction(String avatar, String action) {
    String[] lines = avatar.split("\n", -1);
    StringBuilder head = new StringBuilder(), face = new StringBuilder(), rest = new StringBuilder();
    StringBuilder into = head;
    for (int i = 0; i < lines.length; i++) {
      String l = lines[i];
      if (i == lines.length - 1 && l.isEmpty()) break;
      if (l.startsWith("*   **")) {
        int c = l.indexOf(":**");
        into = c > 6 && isFace(l.substring(6, c)) ? face : rest;
      } else if (into == head && i > 0 && !l.trim().isEmpty()) into = rest;
      into.append(l).append('\n');
    }
    return head.toString() + face + "\n" + action.trim() + "\n\n" + rest;
  }

  /** The group blended avatars go into (besides the usual one). */
  static final String BLENDED_GROUP = "Blended";

  /** Blend with other's line in the request: how much of the pictured person (light, even, strong). */
  static String blendLine(String mix) {
    String m = mix == null ? "" : mix.trim().toLowerCase(Locale.ROOT);
    String how = m.equals("light") ? "mostly the character asked for here, with a light touch of the pictured person (a few of her features)"
        : m.equals("strong") ? "mostly the pictured person, with this request's choices added where they are fixed"
        : "about half of each, mixed evenly";
    return "BLEND WITH THE ATTACHED PICTURE: a picture is attached with this request. Look at the person in it (her face, hair, body, skin, "
        + "clothing and style) and blend her with the character asked for here into one new woman: " + how + ". (If the picture shows no "
        + "person, take its style, colours and mood instead.) Write her as one person, in your sections, without mentioning the picture "
        + "or the blending. After your sections (before any Film script), write one line of its own: \"Blend: used\" when you could see the "
        + "picture and blended her in, or \"Blend: not used\" when you could not see it or did not use it.";
  }

  /** Custom actions' setting "end|random|text 1|text 2" as {at, mode, text 1, text 2}; null when no text is given. */
  static String[] customActions(String spec) {
    String[] f = (spec == null ? "" : spec).split("\\|", -1);
    String at = f.length > 0 && f[0].trim().equalsIgnoreCase("beginning") ? "beginning" : "end";
    String mode = f.length > 1 && f[1].trim().equalsIgnoreCase("both") ? "both" : f.length > 1 && f[1].trim().equalsIgnoreCase("alternate") ? "alternate" : "random";
    String t1 = f.length > 2 ? f[2].trim() : "", t2 = f.length > 3 ? f[3].trim() : "";
    // (Its checkbox unticked, "off" after the texts: that text not used.)
    // (A base text before a text whose "base" box is ticked: "She is" + "smiling at the viewer.")
    // (Its own checkbox unticked, "off" last: the base text kept but not written.)
    String base = f.length > 9 && f[9].trim().equalsIgnoreCase("off") ? "" : f.length > 6 ? f[6].trim() : "";
    if (!base.isEmpty() && f.length > 7 && f[7].trim().equalsIgnoreCase("on")) t1 = (base + " " + t1).trim();
    if (!base.isEmpty() && f.length > 8 && f[8].trim().equalsIgnoreCase("on")) t2 = (base + " " + t2).trim();
    if (f.length > 4 && f[4].trim().equalsIgnoreCase("off")) t1 = "";
    if (f.length > 5 && f[5].trim().equalsIgnoreCase("off")) t2 = "";
    if (t1.isEmpty() && t2.isEmpty()) return null;
    return new String[] {at, mode, t1, t2};
  }

  /** Alternate's turn: the avatars given a custom text so far in this run. */
  static int customTurn;

  /** The action with the custom text(s): one of two at random (random) or both, at its beginning or end. */
  /** Which Custom action text the last avatar was given: 1, 2, 3 (both), 0 none (Film script's Custom additional text 1 and 2). */
  static int customUsed;

  static String withCustom(String action, String[] c, Random random) {
    String text;
    if (c[2].isEmpty() || c[3].isEmpty()) {
      text = c[2].isEmpty() ? c[3] : c[2];
      customUsed = c[2].isEmpty() ? 2 : 1;
    }
    // (Alternate: text 1, text 2, text 1... in the run's order: as many of each.)
    else if ("alternate".equals(c[1])) {
      boolean one = customTurn++ % 2 == 0;
      text = one ? c[2] : c[3];
      customUsed = one ? 1 : 2;
    } else if ("random".equals(c[1])) {
      boolean one = random.nextBoolean();
      text = one ? c[2] : c[3];
      customUsed = one ? 1 : 2;
    } else {
      text = c[2] + " " + c[3];
      customUsed = 3;
    }
    if (action == null || action.trim().isEmpty()) return text;
    return "beginning".equals(c[0]) ? text + " " + action.trim() : action.trim() + " " + text;
  }

  /** Distinct faces: the room kept for her random face's line. */
  static final int FACE_ROOM = 260;
  static final String[][] FACE_PARTS = {
      {"heart-shaped", "round", "long", "square", "diamond-shaped", "oval", "narrow", "wide"},
      {"almond-shaped", "hooded", "deep-set", "wide-set", "close-set", "upturned", "downturned", "large round", "narrow monolid"},
      {"small button", "straight narrow", "aquiline", "broad", "upturned", "slightly crooked", "long straight", "snub", "Roman"},
      {"thin", "full", "wide", "bow-shaped", "uneven", "small", "plump lower"},
      {"thick straight", "thin arched", "bushy", "high arched", "softly rounded", "sparse", "dark heavy"},
      {"high cheekbones", "soft round cheeks", "hollow cheeks", "wide cheekbones", "flat cheekbones"},
      {"a sharp jawline", "a soft jawline", "a strong square jaw", "a pointed chin", "a rounded chin", "a small receding chin"},
      // (No freckles, moles, scars, dimples or clefts: Auto-exclude leaves those words out of the answers on purpose.)
      {"a high forehead", "a small forehead", "a long neck", "a wide mouth", "a gap between her front teeth", "prominent ears", "full cheeks",
          "a delicate nose bridge", "heavy brows over her eyes", "a strong nose"}};

  /** A random face of her own: "a 34-year-old with a square face, hooded eyes, a broad nose, ..." */
  static String randomFace(Random random) {
    return randomFace(random, null);
  }

  /** Random ethnicity: the Ethnicity word list's groups, as a prompt says them. */
  static final String[] ETHNICITIES = {"East Asian", "Southeast Asian", "South Asian", "Middle Eastern", "Black", "Latina", "White European", "Nordic",
      "Indigenous", "Pacific Islander", "mixed-race"};
  static final java.util.regex.Pattern ETHNIC_WORDS = java.util.regex.Pattern.compile("(?i)\\b(?:asian|caucasian|african|black woman|latina|latino|hispanic|"
      + "european|nordic|scandinavian|slavic|middle eastern|arab|persian|indian|pakistani|filipina|thai|vietnamese|chinese|japanese|korean|indigenous|"
      + "native american|polynesian|pacific islander|maori|mixed[- ]race|biracial|multiracial|ethnicity|ethnic|descent|heritage)\\b");

  /**
   * The heritages of each ethnicity (non-white ones): one picked with it, so the faces are not one generic look of the whole group
   * (East Asian: Korean, Japanese, northern Chinese...).
   */
  static final Map<String, String[]> HERITAGES = new HashMap<String, String[]>();
  static {
    HERITAGES.put("east asian", new String[] {"Korean", "Japanese", "northern Chinese", "southern Chinese", "Taiwanese", "Mongolian", "Hong Kong Chinese"});
    HERITAGES.put("southeast asian", new String[] {"Filipina", "Thai", "Vietnamese", "Indonesian", "Malaysian", "Cambodian", "Burmese", "Laotian"});
    HERITAGES.put("south asian", new String[] {"Punjabi", "Tamil", "Bengali", "Gujarati", "Sri Lankan", "Nepali", "Pakistani", "Kashmiri", "Marathi", "Keralite"});
    HERITAGES.put("middle eastern", new String[] {"Persian", "Lebanese", "Turkish", "Egyptian", "Moroccan", "Iraqi", "Syrian", "Gulf Arab", "Kurdish", "Armenian"});
    HERITAGES.put("black", new String[] {"Nigerian", "Ghanaian", "Ethiopian", "Somali", "Kenyan", "Senegalese", "Congolese", "South African", "Jamaican", "Haitian", "African American", "Afro-Brazilian"});
    HERITAGES.put("latina", new String[] {"Mexican", "Colombian", "Brazilian", "Argentine", "Peruvian", "Puerto Rican", "Cuban", "Venezuelan", "Chilean", "Dominican"});
    HERITAGES.put("indigenous", new String[] {"Navajo", "Lakota", "Cree", "Inuit", "Quechua", "Maya", "Aymara", "Aboriginal Australian", "Sámi"});
    HERITAGES.put("pacific islander", new String[] {"Samoan", "Tongan", "Native Hawaiian", "Māori", "Fijian", "Tahitian", "Chamorro"});
    HERITAGES.put("mixed-race", new String[] {"Black and White", "East Asian and White", "Latina and Black", "South Asian and White", "Middle Eastern and White",
        "Black and East Asian", "Indigenous and Latina", "Pacific Islander and East Asian", "Southeast Asian and White"});
  }

  /** "East Asian (Korean heritage)"; a light ethnicity or one not in the list as it is. */
  static String withHeritage(String ethnicity, Random random) {
    String[] h = ethnicity == null ? null : HERITAGES.get(ethnicity.trim().toLowerCase(Locale.ROOT));
    if (h == null) return ethnicity;
    return ethnicity + " (" + h[random.nextInt(h.length)] + " heritage)";
  }

  /** For a non-white ethnicity: her face her own, as varied as real women of that background (null for a light one). */
  static String variedFace(String ethnicity) {
    if (ethnicity == null || LIGHT_NAMES.matcher(ethnicity).find()) return null;
    return "Give her an individual, distinctive face, as varied as real women of that background are (face shape, eye shape, nose, lips, "
        + "bone structure, skin undertone), not a generic or stereotyped face.";
  }

  /** Ethnicities whose answers' light skin, hair and eyes fit (Fit ethnicity leaves them as they are). */
  static final java.util.regex.Pattern LIGHT_NAMES = java.util.regex.Pattern.compile("(?i)\\b(?:white|european|nordic|scandinavian|caucasian|finnish|swedish|norwegian|danish|icelandic|"
      + "slavic|russian|polish|irish|scottish|english|british|german|dutch|baltic)\\b");

  /** Ethnicity mix: "White European 5; Nordic 2; East Asian" as name -> weight (in that order; empty: each of the list, 1). */
  static Map<String, Integer> ethnicityMix(String spec) {
    Map<String, Integer> out = new LinkedHashMap<String, Integer>();
    for (String part : (spec == null ? "" : spec).split("[;,\\n]")) {
      String t = part.trim();
      if (t.isEmpty()) continue;
      java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*?)[\\s:=]*(\\d+)$").matcher(t);
      String name = m.matches() ? m.group(1).trim() : t;
      int w = m.matches() ? Integer.parseInt(m.group(2)) : 1;
      if (name.isEmpty()) continue;
      // (A name of the list as the list writes it: "white european" -> "White European".)
      for (String e : ETHNICITIES) if (e.equalsIgnoreCase(name)) name = e;
      out.put(name, Integer.valueOf(w));
    }
    if (out.isEmpty()) for (String e : ETHNICITIES) out.put(e, Integer.valueOf(1));
    return out;
  }

  /** Art style: {value, what the request and the Style section say}. */
  static final String[][] ART_STYLES = {{"cartoon", "a cartoon: bold outlines, simple shapes and flat bright colours"},
      {"comic", "a comic book illustration: inked outlines, halftone shading and bold colours"},
      {"anime", "anime: clean line art, cel shading and large expressive eyes"},
      {"manga", "a manga illustration: black ink line art and screentone shading"},
      {"chibi", "a cute chibi character: a big head, a small body and simple features"},
      {"3d", "a 3D animated film character: smooth stylized features and soft lighting"},
      {"cel", "a cel-shaded illustration: flat colour areas and crisp shadows"},
      {"watercolor", "a watercolour illustration: soft washes and loose edges"},
      {"oil", "an oil painting: visible brush strokes and rich colours"},
      {"pixel", "pixel art: a low-resolution sprite look with a limited palette"},
      {"popart", "pop art: bold colours, thick outlines and dot patterns"},
      {"sketch", "a pencil sketch: graphite lines and light shading"}};

  /** The art styles' group names (Into groups by trait). */
  static final Map<String, String> ART_NAMES = new HashMap<String, String>();
  static {
    String[][] n = {{"cartoon", "Cartoon"}, {"comic", "Comic book"}, {"anime", "Anime"}, {"manga", "Manga"}, {"chibi", "Chibi"}, {"3d", "3D animated"},
        {"cel", "Cel-shaded"}, {"watercolor", "Watercolour"}, {"oil", "Oil painting"}, {"pixel", "Pixel art"}, {"popart", "Pop art"}, {"sketch", "Pencil sketch"}};
    for (String[] x : n) ART_NAMES.put(x[0], x[1]);
  }
  /** The art style picked last: its group name. */
  static String lastArtName = "";

  /** The picture's style: its words, one at random, or as written; null for realistic (not said). */
  static String artStyle(String v, Random random) {
    v = v == null ? "" : v.trim();
    if (v.isEmpty() || v.equalsIgnoreCase("realistic")) return null;
    if (v.equalsIgnoreCase("random")) {
      String[] s = ART_STYLES[random.nextInt(ART_STYLES.length)];
      lastArtName = ART_NAMES.get(s[0]);
      return s[1];
    }
    for (String[] s : ART_STYLES) if (s[0].equalsIgnoreCase(v)) {
      lastArtName = ART_NAMES.get(s[0]);
      return s[1];
    }
    lastArtName = capital(v);
    return v;
  }

  /** "red" -> "Red". */
  static String capital(String s) {
    return s == null || s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
  }

  /** A hairstyle's group: "long, in a messy bun" -> "Messy bun", "wavy" -> "Wavy hair". */
  static String styleTag(String cut) {
    String st = cut.contains(", ") ? cut.substring(cut.indexOf(", ") + 2) : cut;
    st = st.replaceFirst("^in (?:an? |two )?", "").trim();
    if (cut.contains(", in two")) st = "Two " + st;
    String t = capital(st);
    return t.matches("(?i).*\\b(?:bun|ponytail|braids?|bob|cut|updo|waves|down)$") ? t : t + " hair";
  }

  /** Woman role's ready roles (as Pulsekit's window has them), all ticked. */
  static final String[] ROLE_READY = {"photo model", "actress", "doctor", "nurse", "singer", "musician", "dancer", "athlete", "rock band member",
      "businesswoman", "receptionist", "lawyer", "store seller", "scientist", "university teacher", "anthropologist", "gym instructor", "cowgirl", "maid",
      "princess", "elf", "fairy", "warrior", "knight", "sorceress", "adventurer", "private detective", "agent", "superhero"};

  /** One of the ticked roles ("a nurse", "an elf"), null when Woman role is off or none is ticked. */
  static String womanRole(String[] a, Random random) {
    if (!has(a, "--woman_role")) return null;
    List<String> on = new ArrayList<String>();
    String v = arg(a, "--roles", "").trim();
    if (v.isEmpty()) on.addAll(java.util.Arrays.asList(ROLE_READY));
    else for (String r : v.split(";")) {
      String t = r.trim();
      if (t.isEmpty() || t.startsWith("!")) continue;
      int eq = t.indexOf('=');
      String n = (eq > 0 ? t.substring(eq + 1) : t).trim();
      if (!n.isEmpty()) on.add(n.toLowerCase(Locale.ROOT));
    }
    if (on.isEmpty()) return null;
    String r = on.get(random.nextInt(on.size()));
    return an(r);
  }

  /** Avoid list's ready definitions (as Pulsekit's Avoid list window has them). */
  static final String[] AVOID_READY = {"Missing limbs", "Extra limbs", "Body parts without a body", "Unnatural and impossible postures",
      "Lower and upper body pointing in opposite directions", "Unnatural and impossible body angles", "Unnatural and impossible neck and head angles",
      "Deformation", "Objects in a male mouth", "Opposite sex genitalia"};

  /** The request's Avoid line (null when the Avoid list is off). */
  static String avoidList(String[] a) {
    if (!has(a, "--avoid_list")) return null;
    List<String> rows = new ArrayList<String>();
    for (String r : arg(a, "--avoid_items", "").split(";")) if (!r.trim().isEmpty()) rows.add(r.trim().replaceAll("[.\\s]+$", ""));
    if (rows.isEmpty()) rows.addAll(java.util.Arrays.asList(AVOID_READY));
    StringBuilder sb = new StringBuilder("Avoid: ");
    for (int i = 0; i < rows.size(); i++) sb.append(i == 0 ? "" : "; ").append(rows.get(i).toLowerCase(Locale.ROOT));
    return sb.append(". Every person has natural anatomy: two arms, two legs, a natural posture and angles a body can make, ")
        .append("the head and neck turned naturally, the genitals that belong to their sex.").toString();
  }

  /** Random glasses: the pairs picked from, glasses and (with --sunglasses) sunglasses. */
  static final String[] GLASSES = {"thin round wire-framed glasses", "black rectangular glasses", "tortoiseshell cat-eye glasses", "rimless glasses",
      "thick black-rimmed glasses", "oversized clear-framed glasses", "gold aviator-style glasses", "small oval glasses"};
  static final String[] SUNGLASSES = {"dark aviator sunglasses", "round tinted sunglasses", "oversized black sunglasses", "cat-eye sunglasses",
      "mirrored sport sunglasses", "sunglasses pushed up on her head"};

  /** A pair of glasses for this character (Random glasses: --glasses_chance in a hundred), null for none. */
  static final String[] EXPRESSION_KEYS = {"smiling", "laughing", "soft smile", "serious", "confident", "seductive", "flirty", "playful", "shy", "surprised", "pensive", "dreamy", "calm", "sad", "angry", "excited", "ecstatic", "mischievous", "determined", "nervous", "bored", "tired"};
  static final String[] EXPRESSION_NAMES = {"Smiling", "Laughing", "Soft smile", "Serious", "Confident", "Seductive", "Flirty", "Playful", "Shy", "Surprised", "Pensive", "Dreamy", "Calm", "Sad", "Angry", "Excited", "Ecstatic", "Mischievous", "Determined", "Nervous", "Bored", "Tired"};
  static final String[] EXPRESSION_TEXTS = {"a warm, natural smile", "laughing, eyes crinkled with joy", "a soft, gentle smile", "a serious, focused look", "a confident, self-assured look", "a seductive look, eyes half-closed", "a flirty look and a teasing smile", "a playful, cheeky expression", "a shy look, eyes cast down", "surprised, eyes wide and lips parted", "a pensive, thoughtful look", "a dreamy, faraway gaze", "a calm, relaxed face", "a sad look, eyes glistening", "an angry glare, brows drawn together", "an excited, beaming face", "an ecstatic expression, head tilted back", "a mischievous grin", "a determined look, jaw set", "a nervous look, biting her lip", "a bored, unimpressed look", "a tired look, heavy-lidded eyes"};
  static String lastExpressionName = "";

  /** Her expression's words ("sogni"/empty: null; "random": any; "custom": --expression_text), its group name in lastExpressionName. */
  static String expression(String[] a, Random random) {
    String k = arg(a, "--expression", "").trim().toLowerCase(Locale.ROOT);
    if (k.isEmpty() || k.equals("sogni")) return null;
    if (k.equals("custom")) {
      String own = arg(a, "--expression_text", "").trim().replaceAll("[.\\s]+$", "");
      if (own.isEmpty()) return null;
      lastExpressionName = "Custom expression";
      return own;
    }
    int at = k.equals("random") ? random.nextInt(EXPRESSION_KEYS.length) : java.util.Arrays.asList(EXPRESSION_KEYS).indexOf(k);
    if (at < 0) {
      lastExpressionName = capital(k);
      return k;
    }
    lastExpressionName = EXPRESSION_NAMES[at];
    return EXPRESSION_TEXTS[at];
  }

  static final String[] MAKEUP_KEYS = {"none", "natural", "light", "dewy", "matte", "bronzed", "softglam", "redlip", "winged", "smoky", "pinup", "kbeauty", "goth", "festival", "editorial", "bold", "fullglam"};
  static final String[] MAKEUP_NAMES = {"No makeup", "Natural, barely there", "Light everyday", "Dewy glow", "Matte", "Sun-kissed bronze", "Soft glam", "Classic red lip", "Winged eyeliner", "Smoky eye", "Retro pin-up", "K-beauty", "Gothic dark", "Colourful festival", "Editorial art", "Bold glam", "Full strong glam"};
  static final String[] MAKEUP_TEXTS = {"no makeup at all, her bare natural skin, freckles and pores showing", "barely-there natural makeup: a little concealer, tinted lip balm, groomed brows", "light everyday makeup: a touch of mascara, soft blush and a nude lip", "dewy glowing makeup: luminous skin, highlighter on the cheekbones, glossy lips", "matte makeup: a smooth velvet finish, defined brows, a matte lip", "sun-kissed bronzed makeup: bronzer, warm golden eyeshadow, a peachy lip", "soft glam makeup: blended warm eyeshadow, lashes, contour and a satin lip", "classic makeup with a bold red lip and fine black eyeliner", "sharp winged eyeliner with clean skin and a neutral lip", "smoky eye makeup: dark blended eyeshadow, heavy lashes, a pale lip", "retro pin-up makeup: winged liner, false lashes, a red lip and rosy cheeks", "K-beauty makeup: glass skin, straight soft brows, a gradient tinted lip", "gothic dark makeup: pale skin, black smudged eyeliner, dark plum or black lipstick", "colourful festival makeup: bright eyeshadow, glitter, gems on her face", "editorial artistic makeup: graphic liner, bold colour blocks, a striking look", "bold glam makeup: full coverage, dramatic eyes, strong contour, a deep lip", "strong full glam makeup: flawless full coverage, dramatic false lashes, shimmering cut-crease eyes, sculpted contour, heavy highlighter and overlined glossy lips"};
  static String lastMakeupName = "";

  /** Her makeup's words ("sogni"/empty: null, not said; "random": any), its name kept in lastMakeupName. */
  static String makeup(String v, Random random) {
    String k = v == null ? "" : v.trim().toLowerCase(Locale.ROOT);
    if (k.isEmpty() || k.equals("sogni")) return null;
    int at = k.equals("random") ? random.nextInt(MAKEUP_KEYS.length) : java.util.Arrays.asList(MAKEUP_KEYS).indexOf(k);
    if (at < 0) {
      lastMakeupName = capital(k);
      return k;
    }
    lastMakeupName = MAKEUP_NAMES[at];
    return MAKEUP_TEXTS[at];
  }

  static String glasses(String[] a, Random random) {
    if (!has(a, "--random_glasses")) return null;
    int chance = 25;
    try {
      chance = Math.max(0, Math.min(100, Integer.parseInt(arg(a, "--glasses_chance", "25").trim().replace("%", ""))));
    } catch (NumberFormatException ignored) {
      // 25
    }
    if (random.nextInt(100) >= chance) return null;
    boolean sun = has(a, "--sunglasses") && random.nextInt(GLASSES.length + SUNGLASSES.length) >= GLASSES.length;
    String[] from = sun ? SUNGLASSES : GLASSES;
    return from[random.nextInt(from.length)];
  }

  /** Her skin tone (Pulsekit chooses): for White European and Nordic how tanned she is; for the others their own tones. */
  static final String[] SKIN_LIGHT = {"pale porcelain skin", "fair skin", "fair skin with a light tan", "lightly tanned skin", "sun-kissed golden tan skin",
      "deeply tanned skin"};
  static final String[] SKIN_OTHER = {"light skin", "light olive skin", "olive skin", "warm golden-brown skin", "medium brown skin", "rich brown skin",
      "deep brown skin", "dark ebony skin"};
  /** Each ethnicity's own tones (indexes into SKIN_OTHER, from..to). */
  static final Map<String, int[]> SKIN_RANGE = new HashMap<String, int[]>();
  static {
    SKIN_RANGE.put("east asian", new int[] {0, 3});
    SKIN_RANGE.put("southeast asian", new int[] {1, 4});
    SKIN_RANGE.put("south asian", new int[] {2, 6});
    SKIN_RANGE.put("middle eastern", new int[] {1, 4});
    SKIN_RANGE.put("black", new int[] {4, 7});
    SKIN_RANGE.put("latina", new int[] {1, 5});
    SKIN_RANGE.put("indigenous", new int[] {2, 5});
    SKIN_RANGE.put("pacific islander", new int[] {3, 6});
    SKIN_RANGE.put("mixed-race", new int[] {1, 6});
  }

  static String pickSkin(String ethnicity, Random random) {
    String e = ethnicity == null ? "" : ethnicity.toLowerCase(Locale.ROOT).trim();
    if (e.isEmpty() || LIGHT_NAMES.matcher(e).find()) return SKIN_LIGHT[random.nextInt(SKIN_LIGHT.length)];
    int[] r = SKIN_RANGE.get(e);
    if (r == null) r = new int[] {0, SKIN_OTHER.length - 1};
    return SKIN_OTHER[r[0] + random.nextInt(r[1] - r[0] + 1)];
  }

  /** Her eye colour (Pulsekit chooses): light ethnicities any, the others mostly dark (now and then hazel, amber or green). */
  static final String[] EYES_LIGHT = {"bright blue", "pale blue", "grey-blue", "grey", "green", "blue-green", "hazel", "amber", "light brown", "brown"};
  static final String[] EYES_DARK = {"dark brown", "dark brown", "brown", "brown", "deep black-brown", "warm chestnut brown"};
  static final String[] EYES_RARE = {"hazel", "amber", "green", "light brown"};

  static String pickEyes(String ethnicity, Random random) {
    String e = ethnicity == null ? "" : ethnicity.toLowerCase(Locale.ROOT).trim();
    if (e.isEmpty() || LIGHT_NAMES.matcher(e).find()) return EYES_LIGHT[random.nextInt(EYES_LIGHT.length)];
    int rare = e.equals("mixed-race") || e.equals("latina") || e.equals("middle eastern") ? 30 : 10;
    if (random.nextInt(100) < rare) return EYES_RARE[random.nextInt(EYES_RARE.length)];
    return EYES_DARK[random.nextInt(EYES_DARK.length)];
  }

  /** Her lip colour and eyeshadow (Pulsekit chooses); with Makeup none or natural only natural lips and no eyeshadow. */
  static final String[] LIPS_NATURAL = {"natural pink lips", "soft rosy lips", "natural nude lips", "peachy lips", "berry-tinted natural lips"};
  static final String[] LIPS_COLOUR = {"classic red lipstick", "deep wine lipstick", "bright coral lipstick", "soft pink lipstick", "nude beige lipstick",
      "mauve lipstick", "plum lipstick", "glossy cherry lips", "matte brick-red lipstick", "hot pink lipstick", "caramel brown lipstick", "dark berry lipstick"};
  static final String[] EYESHADOWS = {"smoky grey eyeshadow", "warm bronze eyeshadow", "soft champagne eyeshadow", "golden shimmer eyeshadow",
      "dusty rose eyeshadow", "deep plum eyeshadow", "emerald green eyeshadow", "navy blue eyeshadow", "copper eyeshadow", "taupe brown eyeshadow",
      "silver shimmer eyeshadow", "lilac eyeshadow"};

  static boolean bareFace(String[] a) {
    String m = arg(a, "--makeup", "").trim().toLowerCase(Locale.ROOT);
    return m.equals("none") || m.equals("natural");
  }

  static String pickLips(String[] a, Random random) {
    if (bareFace(a) || random.nextInt(100) < 25) return LIPS_NATURAL[random.nextInt(LIPS_NATURAL.length)];
    return LIPS_COLOUR[random.nextInt(LIPS_COLOUR.length)];
  }

  /** Null: no eyeshadow (bare face, or now and then none). */
  static String pickEyeshadow(String[] a, Random random) {
    if (bareFace(a) || random.nextInt(100) < 25) return null;
    return EYESHADOWS[random.nextInt(EYESHADOWS.length)];
  }

  /** Her nails (Pulsekit chooses): length, shape and manicure, polish colour (none with Makeup No makeup or Natural, now and then). */
  static final String[] NAIL_LENGTHS = {"short", "short", "medium-length", "medium-length", "long", "very long"};
  static final String[] NAIL_SHAPES = {"rounded", "square", "oval", "almond-shaped", "coffin-shaped", "stiletto"};
  static final String[] NAIL_STYLES = {"a plain manicure", "a French manicure", "a glossy gel manicure", "a matte manicure", "an ombre manicure",
      "chrome nails", "glitter nails", "nail art with small designs"};
  static final String[] NAIL_COLOURS = {"red", "deep burgundy", "soft pink", "nude beige", "milky white", "black", "navy blue", "emerald green",
      "lilac", "coral", "gold", "silver", "cherry red", "pastel blue", "mauve", "hot pink"};
  /** Rings and bracelets (Pulsekit chooses): null, none. */
  static final String[] RINGS = {"a thin gold ring", "a silver band ring", "stacked gold rings", "a statement cocktail ring", "a diamond solitaire ring",
      "a few silver rings", "a signet ring", "a turquoise stone ring", "minimalist stacking rings", "a pearl ring"};
  static final String[] BRACELETS = {"a delicate gold chain bracelet", "a silver cuff bracelet", "stacked bangles", "a tennis bracelet", "a beaded bracelet",
      "a leather wrap bracelet", "a charm bracelet", "a thin silver chain bracelet", "a wooden bead bracelet", "a gold bangle"};

  static String pickNails(String[] a, Random random) {
    String len = NAIL_LENGTHS[random.nextInt(NAIL_LENGTHS.length)];
    String shape = len.equals("short") ? (random.nextBoolean() ? "rounded" : "square") : NAIL_SHAPES[random.nextInt(NAIL_SHAPES.length)];
    if (bareFace(a) || random.nextInt(100) < 15) return len + " " + shape + " natural nails, unpolished";
    String style = NAIL_STYLES[random.nextInt(NAIL_STYLES.length)];
    if (style.equals("a French manicure")) return len + " " + shape + " nails with a French manicure";
    String colour = NAIL_COLOURS[random.nextInt(NAIL_COLOURS.length)];
    return len + " " + shape + " nails, " + style + " in " + colour;
  }

  /** "the colour" of nails (for her group), or "natural". */
  static String nailTag(String nails) {
    if (nails.contains("unpolished")) return "Natural nails";
    if (nails.contains("French manicure")) return "French manicure";
    int at = nails.lastIndexOf(" in ");
    return at < 0 ? "Manicured nails" : capital(nails.substring(at + 4)) + " nails";
  }

  /** Earrings and a necklace (Pulsekit chooses): null, none. */
  static final String[] EARRINGS = {"small gold studs", "silver hoop earrings", "large gold hoops", "pearl stud earrings", "diamond studs",
      "long dangling earrings", "drop earrings with a gemstone", "tiny silver huggies", "tassel earrings", "chandelier earrings", "ear cuffs",
      "geometric statement earrings"};
  static final String[] NECKLACES = {"a delicate gold chain", "a thin silver chain with a small pendant", "a pearl necklace", "a choker",
      "a layered gold necklace", "a locket on a fine chain", "a gemstone pendant", "a beaded necklace", "a statement collar necklace",
      "a cross pendant", "a coin pendant necklace", "a velvet ribbon choker"};

  static String pickEarrings(Random random) {
    return random.nextInt(100) < 25 ? null : EARRINGS[random.nextInt(EARRINGS.length)];
  }

  static String pickNecklace(Random random) {
    return random.nextInt(100) < 40 ? null : NECKLACES[random.nextInt(NECKLACES.length)];
  }

  static String pickRings(Random random) {
    return random.nextInt(100) < 35 ? null : RINGS[random.nextInt(RINGS.length)];
  }

  static String pickBracelet(Random random) {
    return random.nextInt(100) < 45 ? null : BRACELETS[random.nextInt(BRACELETS.length)];
  }

  /** Her body type (Pulsekit chooses). */
  static final String[] BODY_TYPES = {"slim", "petite", "slender and tall", "athletic", "toned and fit", "average build", "curvy", "hourglass figure",
      "voluptuous", "pear-shaped", "full-figured", "muscular"};

  /** Her hair's length and style (Pulsekit chooses): {style, the length it goes with, "" any}. */
  static final String[] HAIR_LENGTHS = {"very short", "short", "chin-length", "shoulder-length", "mid-back length", "long", "very long"};
  static final String[][] HAIR_STYLES = {{"straight and loose", ""}, {"wavy", ""}, {"curly", ""}, {"in loose beach waves", ""}, {"in a high ponytail", "long"},
      {"in a low ponytail", "long"}, {"in a messy bun", "long"}, {"in a sleek high bun", "long"}, {"in a single braid", "long"}, {"in two braids", "long"},
      {"in a pixie cut", "short"}, {"in a bob", "chin-length"}, {"layered", ""}, {"side-swept", ""}, {"in an elegant updo", "long"}, {"half up, half down", "long"}};

  /**
   * Her hair as Hair length and Hairstyle say: each random (one that goes with the other), "sogni" (left out), or the one named;
   * null when both are left to Sogni.
   */
  static String hairCut(String length, String style, Random random) {
    String l = length == null ? "" : length.trim(), s = style == null ? "" : style.trim();
    boolean lr = l.isEmpty() || l.equalsIgnoreCase("random"), sr = s.isEmpty() || s.equalsIgnoreCase("random");
    boolean ls = l.equalsIgnoreCase("sogni"), ss = s.equalsIgnoreCase("sogni");
    if (lr && sr) return hairCut(random);
    if (ls && ss) return null;
    // The style named (or random among those that go with the length named).
    String[] st = null;
    if (!sr && !ss) {
      for (String[] h : HAIR_STYLES) if (h[0].equalsIgnoreCase(s) || h[0].replaceFirst("^in an? ", "").equalsIgnoreCase(s)) st = h;
      if (st == null) st = new String[] {s, ""};
    } else if (sr) {
      java.util.List<String[]> fit = new java.util.ArrayList<String[]>();
      for (String[] h : HAIR_STYLES) if (ls || lr || goesWith(h[1], l)) fit.add(h);
      if (fit.isEmpty()) fit.add(HAIR_STYLES[0]);
      st = fit.get(random.nextInt(fit.size()));
    }
    String len = null;
    if (!lr && !ls) len = l;
    else if (lr) len = lengthFor(st == null ? "" : st[1], random);
    if (st == null) return len;
    return len == null ? st[0] : len + ", " + st[0];
  }

  /** Whether a style's length ("long", "short", "chin-length", "" any) goes with the length named. */
  static boolean goesWith(String need, String length) {
    if (need.isEmpty()) return true;
    int at = java.util.Arrays.asList(HAIR_LENGTHS).indexOf(length.toLowerCase(Locale.ROOT));
    if (need.equals("short")) return at >= 0 && at <= 1;
    if (need.equals("chin-length")) return at == 2;
    if (need.equals("long")) return at >= 3;
    return true;
  }

  /** A length that goes with a style's ("" any). */
  static String lengthFor(String need, Random random) {
    if (need.equals("short")) return random.nextBoolean() ? "very short" : "short";
    if (need.equals("chin-length")) return "chin-length";
    if (need.equals("long")) return HAIR_LENGTHS[3 + random.nextInt(HAIR_LENGTHS.length - 3)];
    return HAIR_LENGTHS[random.nextInt(HAIR_LENGTHS.length)];
  }

  /** "long, wavy" / "chin-length, in a bob": a length and a style that go together. */
  static String hairCut(Random random) {
    String[] st = HAIR_STYLES[random.nextInt(HAIR_STYLES.length)];
    String len;
    if (st[1].equals("short")) len = random.nextBoolean() ? "very short" : "short";
    else if (st[1].equals("chin-length")) len = "chin-length";
    else if (st[1].equals("long")) len = HAIR_LENGTHS[3 + random.nextInt(HAIR_LENGTHS.length - 3)];
    else len = HAIR_LENGTHS[random.nextInt(HAIR_LENGTHS.length)];
    return len + ", " + st[0];
  }

  /** A random face without her age (Pulsekit chooses her face): "an oval face, hooded eyes, a broad nose, full lips, ...". */
  static String faceOnly(Random random) {
    String[] p = new String[FACE_PARTS.length];
    for (int k = 0; k < p.length; k++) p[k] = FACE_PARTS[k][random.nextInt(FACE_PARTS[k].length)];
    return an(p[0] + " face") + ", " + p[1] + " eyes, " + an(p[2] + " nose") + ", " + p[3] + " lips, " + p[4] + " eyebrows, " + p[5] + ", " + p[6] + " and " + p[7];
  }

  /** Hair colours Pulsekit chooses from (Pulsekit chooses ethnicity and hair colour), the dark ones first. */
  static final String[] HAIR_COLOURS = {"black", "dark brown", "chestnut brown", "light brown", "auburn", "red", "copper", "strawberry blonde",
      "honey blonde", "golden blonde", "ash blonde", "platinum blonde"};
  static final String[] DARK_HAIR = {"black", "dark brown", "chestnut brown"};

  /**
   * A hair colour: from Hair colour mix ("red 3; blonde 2; black"; empty: each of HAIR_COLOURS as likely); with Fit ethnicity and an
   * ethnicity other than White European or Nordic, a dark one only (light ones there made dark anyway).
   */
  static String pickHair(String spec, String ethnicity, boolean fit, Random random) {
    Map<String, Integer> mix = new LinkedHashMap<String, Integer>();
    for (String part : (spec == null ? "" : spec).split("[;,\n]")) {
      String t = part.trim();
      if (t.isEmpty()) continue;
      java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*?)[\\s:=]*(\\d+)$").matcher(t);
      String name = m.matches() ? m.group(1).trim() : t;
      if (!name.isEmpty()) mix.put(name.toLowerCase(Locale.ROOT), Integer.valueOf(m.matches() ? Integer.parseInt(m.group(2)) : 1));
    }
    if (mix.isEmpty()) for (String h : HAIR_COLOURS) mix.put(h, Integer.valueOf(1));
    if (fit && ethnicity != null && !LIGHT_NAMES.matcher(ethnicity).find()) {
      Map<String, Integer> dark = new LinkedHashMap<String, Integer>();
      for (Map.Entry<String, Integer> e : mix.entrySet()) if (!LIGHT_HAIR.matcher(e.getKey()).find()) dark.put(e.getKey(), e.getValue());
      if (dark.isEmpty()) for (String h : DARK_HAIR) dark.put(h, Integer.valueOf(1));
      mix = dark;
    }
    return pickEthnicity(mix, random);
  }

  /** One of the mix, as likely as its weight says (all 0: none). */
  static String pickEthnicity(Map<String, Integer> mix, Random random) {
    int total = 0;
    for (Integer w : mix.values()) total += Math.max(0, w.intValue());
    if (total <= 0) return null;
    int at = random.nextInt(total);
    for (Map.Entry<String, Integer> e : mix.entrySet()) {
      at -= Math.max(0, e.getValue().intValue());
      if (at < 0) return e.getKey();
    }
    return null;
  }

  /** Whether her face's sections (or the title's line) already name an ethnicity. */
  static boolean namesEthnicity(String avatar) {
    for (String l : avatar.split("\n")) {
      if (!l.startsWith("*   **")) continue;
      int c = l.indexOf(":**");
      if (c > 6 && (isFace(l.substring(6, c)) || l.substring(6, c).toLowerCase(Locale.ROOT).contains("ethnic")) && ETHNIC_WORDS.matcher(l).find()) return true;
    }
    return false;
  }

  /** As randomFace(random), with her ethnicity in it (null: none said). */
  static String randomFace(Random random, String ethnicity) {
    int age = 19 + random.nextInt(32);
    String[] p = new String[FACE_PARTS.length];
    for (int k = 0; k < p.length; k++) p[k] = FACE_PARTS[k][random.nextInt(FACE_PARTS[k].length)];
    return an(age + "-year-old " + (ethnicity == null ? "" : ethnicity + " ") + "woman") + " with " + an(p[0] + " face") + ", " + p[1] + " eyes, " + an(p[2] + " nose") + ", " + p[3]
        + " lips, " + p[4] + " eyebrows, " + p[5] + ", " + p[6] + " and " + p[7];
  }

  /** "a" or "an" before the words ("an oval face", "an 18-year-old", "a upturned" no more). */
  static String an(String w) {
    String l = w.toLowerCase(Locale.ROOT);
    boolean vowel = l.length() > 0 && ("aeiou".indexOf(l.charAt(0)) >= 0 || l.startsWith("8") || l.startsWith("11-") || l.startsWith("18-"));
    return (vowel ? "an " : "a ") + w;
  }

  static final java.util.regex.Pattern LIGHT_SKIN = java.util.regex.Pattern.compile("(?i)\\b(?:fair|pale|porcelain|ivory|alabaster|milky|creamy|light|rosy|peachy|snow[- ]white)[- ](skinned|skin|complexion)\\b");
  static final java.util.regex.Pattern LIGHT_HAIR = java.util.regex.Pattern.compile("(?i)\\b(?:platinum[- ]blonde?|strawberry[- ]blonde?|honey[- ]blonde?|ash[- ]blonde?|golden[- ]blonde?|dirty[- ]blonde?|sandy[- ]blonde?|light[- ]brown|blonde?|platinum|ginger|auburn|copper|strawberry|golden|flaxen|red)\\b");
  static final java.util.regex.Pattern LIGHT_EYES = java.util.regex.Pattern.compile("(?i)\\b(?:icy[- ]blue|light[- ]blue|bright[- ]blue|blue[- ]green|grey[- ]blue|gray[- ]blue|blue|green|grey|gray|hazel|light-colou?red|pale)\\b");

  /**
   * Fit ethnicity: her face's sections made to fit the ethnicity drawn (White European and Nordic: left as they are). Her
   * skin's section left out (the render gives the ethnicity's own); a light skin said elsewhere ("fair skin") "natural
   * skin"; light hair colours made dark and light eyes dark brown (mixed-race: the skin only).
   */
  static String fitEthnicity(String avatar, String ethnicity) {
    boolean light = LIGHT_NAMES.matcher(ethnicity).find();
    boolean mixed = ethnicity.startsWith("mixed");
    if (light) return avatar;
    StringBuilder out = new StringBuilder();
    for (String l : avatar.split("\n", -1)) {
      if (l.startsWith("*   **")) {
        int c = l.indexOf(":**");
        String k = c > 6 ? l.substring(6, c).toLowerCase(Locale.ROOT) : "";
        if (c > 6 && isFace(k)) {
          if ((k.contains("skin") || k.contains("complexion")) && !k.contains("hair") && !k.contains("eye")) continue;
          String head = l.substring(0, c + 3), body = l.substring(c + 3);
          body = LIGHT_SKIN.matcher(body).replaceAll("natural $1");
          if (!light && !mixed) {
            if (k.contains("hair") || body.toLowerCase(Locale.ROOT).contains("hair")) body = LIGHT_HAIR.matcher(body).replaceAll("dark");
            if (k.contains("eye") || body.toLowerCase(Locale.ROOT).contains("eyes")) body = LIGHT_EYES.matcher(body).replaceAll("dark brown");
            body = body.replaceAll("(?i)\\bdark(?:[ -]dark)+\\b", "dark").replaceAll("(?i)\\bdark brown(?:[ -]dark brown)+\\b", "dark brown");
          }
          l = head + body;
        }
      }
      out.append(l).append('\n');
    }
    String r = out.toString();
    return r.endsWith("\n\n") ? r.substring(0, r.length() - 1) : r;
  }

  /** Her random face as the first section, right after the title. */
  static String withFace(String avatar, String face) {
    return withSection(avatar, "Distinct face", face);
  }

  /** A section of its own right after the title. */
  static String withSection(String avatar, String key, String value) {
    String line = "*   **" + key + ":** " + value + "\n";
    int nl = avatar.indexOf('\n');
    return nl < 0 ? avatar + "\n" + line : avatar.substring(0, nl + 1) + line + avatar.substring(nl + 1);
  }

  /** Whether a section tells who she is: her face, hair, skin or look ("Eyes and eyewear", "Facial features and makeup"). */
  static boolean isFace(String k) {
    for (String w : k.toLowerCase(Locale.ROOT).split("[^a-z]+")) if (FACE_WORDS.contains(w)) return true;
    return false;
  }

  /** This avatar's face: an answer with the most face sections among those not used for a face yet in this run, at random. */
  static int faceSource(List<Map<String, String>> texts, List<String> chosen, Random random) {
    if (FACE_OF != texts) {
      FACE_OF = texts;
      FACE_N = new int[texts.size()];
      for (int i = 0; i < texts.size(); i++) for (String k : texts.get(i).keySet()) if (isFace(k)) FACE_N[i]++;
      FACES.clear();
    }
    Set<String> ok = new HashSet<String>(chosen);
    List<Integer> c = new ArrayList<Integer>();
    List<Double> w = new ArrayList<Double>();
    for (int pass = 0; pass < 2 && c.isEmpty(); pass++) {
      // (Every answer with a face used once already: used again.)
      if (pass == 1) FACES.clear();
      for (int i = 0; i < texts.size(); i++) {
        if (FACE_N[i] < 2 || FACES.contains(i)) continue;
        int n = 0;
        for (String k : texts.get(i).keySet()) if (isFace(k) && ok.contains(k)) n++;
        if (n < 2) continue;
        c.add(i);
        // (A fuller face more likely: four of its sections over two.)
        w.add((double) n * n);
      }
    }
    if (c.isEmpty()) return -1;
    int at = c.get(pick(w, random));
    FACES.add(at);
    return at;
  }
  /** How often a section's text was used in this run (--variety). */
  static final Map<String, Integer> USES = new HashMap<String, Integer>();
  static final Set<String> COMMON_WORDS = new HashSet<String>(java.util.Arrays.asList("with", "that", "this", "which", "from", "into", "onto", "over", "under", "their", "there", "they",
      "have", "has", "been", "being", "were", "very", "slightly", "appears", "appear", "seems", "seem", "visible", "looks", "look", "also", "some", "more", "most", "while", "where",
      "her", "hers", "she", "is", "are", "and", "the", "its", "it's", "both", "each", "other", "small", "light", "dark", "medium", "left", "right", "side", "sides", "around", "upper", "lower",
      "front", "back", "part", "parts", "worn", "wears", "wearing", "style", "styled", "shape", "shaped", "color", "colour", "tone", "toned", "features", "feature", "subtle", "natural"));

  /** A text's own words (4 letters or more, not the common ones). */
  static Set<String> words(String text) {
    Set<String> out = new HashSet<String>();
    for (String w : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) if (w.length() >= 4 && !COMMON_WORDS.contains(w)) out.add(w);
    return out;
  }

  /** Whether a text has every word of a term ("red hair": "red, wavy hair"; "1950s": "1950s-era"). */
  static boolean matches(String text, String term) {
    if (text == null) return false;
    String low = text.toLowerCase(Locale.ROOT);
    for (String w : term.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
      if (w.isEmpty()) continue;
      if (!Pattern.compile("(?<![a-z0-9])" + Pattern.quote(w)).matcher(low).find()) return false;
    }
    return true;
  }

  /** A section's text's weight: more with the words the avatar has (--character_model), less for one used already (--variety). */
  static double weight(String key, String text, Set<String> soFar) {
    double w = 1;
    if (COHERENT && !soFar.isEmpty()) {
      Set<String> mine = words(text);
      int shared = 0;
      for (String x : mine) if (soFar.contains(x)) shared++;
      w += 6.0 * shared / Math.max(1, Math.min(mine.size(), 12));
    }
    if (VARIETY) {
      Integer u = USES.get(key + "\n" + text);
      if (u != null) w /= 1 + 3 * u;
    }
    return w;
  }

  /** An index picked by its weight. */
  static int pick(List<Double> w, Random random) {
    double sum = 0;
    for (double x : w) sum += x;
    double r = random.nextDouble() * sum;
    for (int i = 0; i < w.size(); i++) {
      r -= w.get(i);
      if (r < 0) return i;
    }
    return w.size() - 1;
  }

  // ---- Sogni writes them ----

  static final String SOGNI_WRITES = "--sogni_writes", SOGNI_PROMPT = "--sogni_prompt", SOGNI_AGE = "--sogni_age";

  /** Mode's framing for one avatar: --mode a Framing group (empty: Full body; "random": any group's), a text of it at random. */
  static String framing(String[] a, Class<?> pk, Random random) {
    String mode = arg(a, "--mode", "").trim();
    if (mode.isEmpty()) mode = "Full body";
    List<String> texts = new ArrayList<String>();
    if (pk != null) {
      try {
        texts = call(pk, "framings", mode);
      } catch (Exception ignored) {
        texts = new ArrayList<String>();
      }
    }
    if (texts.isEmpty()) {
      // (Outside Pulsekit, or the group gone: the first two framings as they were.)
      boolean any = mode.equalsIgnoreCase("random");
      if (any || mode.toLowerCase(Locale.ROOT).startsWith("portrait")) texts.add(PORTRAIT_LINE);
      if (any || mode.toLowerCase(Locale.ROOT).startsWith("full")) texts.add(FULL_BODY_LINE);
      if (any || mode.toLowerCase(Locale.ROOT).startsWith("torso")) texts.add(TORSO_LINE);
    }
    return texts.isEmpty() ? null : texts.get(random.nextInt(texts.size())).trim();
  }

  /**
   * The additional text for one avatar: text 1 and text 2 as ticked (2 after 1); with --additional_random and both ticked, text 1,
   * text 2 or both at random (random null: both, as the room kept for them).
   */
  static String additional(String[] a, Random random) {
    String t1 = has(a, "--use_additional_text") ? arg(a, "--additional_text", "").replace("\r", "").trim() : "";
    String t2 = has(a, "--use_additional_text2") ? arg(a, "--additional_text2", "").replace("\r", "").trim() : "";
    String t3 = has(a, "--use_additional_text3") ? arg(a, "--additional_text3", "").replace("\r", "").trim() : "";
    List<String> used = new ArrayList<String>();
    for (String t : new String[] {t1, t2, t3}) if (!t.isEmpty()) used.add(t);
    // Random: any of them, any two or all (each way as likely), in their order.
    int pick = (1 << used.size()) - 1;
    if (random != null && has(a, "--additional_random") && used.size() > 1) pick = 1 + random.nextInt(pick);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < used.size(); i++) if ((pick & (1 << i)) != 0) sb.append(sb.length() == 0 ? "" : "\n").append(used.get(i));
    return sb.toString();
  }

  /** Camera direction's choices: {value, what the request and the Framing section say}. */
  static final String[][] CAMERA_DIRECTIONS = {{"front", "from the front, she faces the camera"}, {"three-quarter left", "from her left at a three-quarter angle"},
      {"three-quarter right", "from her right at a three-quarter angle"}, {"left side", "from her left side, in profile"}, {"right side", "from her right side, in profile"},
      {"behind", "from behind her, her back to the camera, her head turned slightly"}, {"over the shoulder", "from behind over her shoulder, she looks back at the camera"},
      {"pov", "as seen through the viewer's own eyes (POV, point of view), close to her, she looks into the camera as if at the viewer"},
      {"pov front", "as seen through the viewer's own eyes (POV) straight in front of her, face to face, close to her, she looks straight into the camera as if at the viewer"},
      {"pov front below", "as seen through the viewer's own eyes (POV) in front of her and below her, close to her, looking up at her face, she looks down into the camera as if at the viewer"}};
  /** Camera height's choices. */
  static final String[][] CAMERA_HEIGHTS = {{"eye level", "at her eye level"}, {"above", "from slightly above, looking down at her (high angle)"},
      {"waist level", "at her waist level"}, {"below", "from below, looking up at her (low angle)"}, {"overhead", "from directly above (bird's-eye view)"}, {"ground level", "from ground level, looking up (worm's-eye view)"}};

  /** The close zooms' framings: said instead of the Framing (Full body's head to feet won over a close zoom). */
  static final Map<String, String> ZOOM_FRAMES = new HashMap<String, String>();
  static {
    ZOOM_FRAMES.put("close", "A close-up: her head and shoulders fill the frame, the camera zoomed in close on her; nothing below her chest is in the picture");
    ZOOM_FRAMES.put("very close", "An extreme close-up: only her face fills the whole frame, cropped at the forehead and the chin, the camera zoomed in very close");
    ZOOM_FRAMES.put("face portrait", "A very close face portrait: only her face fills the frame, from the forehead to the chin, every detail of her eyes, skin and lips sharp, the background softly blurred");
    ZOOM_FRAMES.put("tight", "A tight close-up: her face and shoulders fill the frame, nothing below her collarbones in the picture");
  }

  /** The arguments with Camera zoom's Random picked (one zoom for the framing and the camera line alike). */
  static String[] zoomPicked(String[] a, Random random) {
    String z = arg(a, "--camera_zoom", "").trim().toLowerCase(Locale.ROOT);
    if (!z.equals("random")) return a;
    String[] out = a.clone();
    for (int i = 0; i + 1 < out.length; i++) if (out[i].equals("--camera_zoom")) out[i + 1] = CAMERA_ZOOMS[random.nextInt(CAMERA_ZOOMS.length)][0];
    return out;
  }

  /** The close zoom's framing, null for the others. */
  static String zoomFraming(String[] a) {
    return ZOOM_FRAMES.get(arg(a, "--camera_zoom", "").trim().toLowerCase(Locale.ROOT));
  }

  /** Camera zoom's choices. */
  static final String[][] CAMERA_ZOOMS = {{"wide", "zoomed out wide, a wide-angle view with much of the place around her"}, {"normal", "a natural, normal zoom"},
      {"close", "zoomed in close on her"}, {"very close", "zoomed in very close, an extreme close-up"},
      {"face portrait", "zoomed in very close on her face, a face portrait"}, {"tight", "zoomed in tight, her face and shoulders filling the frame"},
      {"telephoto", "a long telephoto zoom from far away, the background compressed and softly blurred"}};

  /** The camera's direction and height for one avatar ("Camera: from her left side, from below…."), null when neither is set. */
  static String camera(String[] a, Random random) {
    String d = cameraPart(CAMERA_DIRECTIONS, arg(a, "--camera_direction", ""), random), h = cameraPart(CAMERA_HEIGHTS, arg(a, "--camera_height", ""), random);
    String z = cameraPart(CAMERA_ZOOMS, arg(a, "--camera_zoom", ""), random);
    String pov = has(a, "--camera_pov") ? POV_LINE : null;
    if (d == null && h == null && z == null) return pov;
    List<String> cs = new ArrayList<String>();
    for (String x : new String[] {d, h, z}) if (x != null) cs.add(x);
    String c = "Camera: " + String.join(", ", cs) + ".";
    return pov == null ? c : pov + " " + c;
  }

  /** Film script's roles: who writes it (the request's words), and its group in Pulsekit's Film script table. */
  static final String[] FILM_ROLE_KEYS = {"professional", "semiprofessional", "amateur", "pov"};
  static final Map<String, String> FILM_ROLES = new HashMap<String, String>(), FILM_ROLE_NAMES = new HashMap<String, String>();
  static {
    FILM_ROLES.put("professional", "a professional video director (a shot list with shot sizes, camera moves, lighting and takes)");
    FILM_ROLES.put("semiprofessional", "a semi-professional videographer (a few planned shots, simple camera moves, natural light)");
    FILM_ROLES.put("amateur", "an amateur filming with a phone (simple handheld shots, little planning)");
    FILM_ROLES.put("pov", "a POV home video (one handheld camera seen through the eyes of the person filming, who talks to her; natural sound)");
    FILM_ROLE_NAMES.put("professional", "Professional video director");
    FILM_ROLE_NAMES.put("semiprofessional", "Semi-professional");
    FILM_ROLE_NAMES.put("amateur", "Amateur");
    FILM_ROLE_NAMES.put("pov", "POV home video");
  }

  /** Film script's Lighting choices: {value, what the request says}. */
  static final String[][] FILM_LIGHTS = {{"daylight", "natural daylight"}, {"golden hour", "warm golden-hour sunlight, low and soft"},
      {"studio", "soft, even studio light"}, {"low-key", "low-key and moody, deep shadows, one soft light on her"},
      {"high-key", "high-key and bright, few shadows"}, {"candlelight", "warm, flickering candlelight"}, {"neon", "colored neon light"},
      {"night", "night, lit by street lights"}, {"backlit", "backlit, her outline glowing, almost a silhouette"}, {"overcast", "soft, overcast daylight"}};

  /** Film script's Camera movement choices: {value, what the request says}. */
  static final String[][] FILM_MOVES = {{"static", "static, locked off on a tripod, no camera movement"}, {"push in", "a slow push in towards her"},
      {"pull out", "a slow pull out away from her"}, {"pan left", "a slow pan to the left"}, {"pan right", "a slow pan to the right"},
      {"tilt up", "a slow tilt up"}, {"tilt down", "a slow tilt down"}, {"tracking", "tracking, the camera follows her as she moves"},
      {"orbit", "a slow orbit around her"}, {"handheld", "handheld, natural slight shake"}, {"crane up", "a crane shot rising up"},
      {"crane down", "a crane shot coming down"}};

  static String filmMove(String v, Random random) {
    v = v == null ? "" : v.trim().toLowerCase(Locale.ROOT);
    if (v.isEmpty()) return null;
    if (v.equals("random")) return FILM_MOVES[random.nextInt(FILM_MOVES.length)][1];
    for (String[] m : FILM_MOVES) if (m[0].equals(v)) return m[1];
    return v;
  }

  /** Film script's Scene mood and intensity: {value, what the request says}. */
  static final String[][] FILM_MOODS = {{"romantic", "romantic"}, {"tender", "tender and loving"}, {"playful", "playful and teasing"},
      {"passionate", "passionate"}, {"sensual", "sensual and slow"}, {"seductive", "seductive"}, {"mysterious", "mysterious"}, {"dreamy", "dreamy"},
      {"melancholic", "melancholic"}, {"joyful", "joyful"}, {"tense", "tense"}, {"dark", "dark and brooding"}, {"dramatic", "dramatic"}};
  static final String[][] FILM_INTENSITIES = {{"romantic", "romantic and gentle"}, {"sensual", "sensual, slow and intimate"},
      {"steamy", "steamy and heated"}, {"explicit", "sexually explicit"}, {"intense", "intense and explicit, fast and physical"},
      {"hardcore", "very intense, hardcore and fully explicit"}};

  /** A mood or intensity value: its words, one at random ("random"), or one's own ("custom:..."); null when not said. */
  static String filmPick(String[][] list, String v, Random random) {
    v = v == null ? "" : v.trim();
    if (v.isEmpty()) return null;
    if (v.toLowerCase(Locale.ROOT).startsWith("custom:")) {
      String own = v.substring(7).trim().replaceAll("[.\\s]+$", "");
      return own.isEmpty() ? null : own;
    }
    if (v.equalsIgnoreCase("random")) return list[random.nextInt(list.length)][1];
    for (String[] m : list) if (m[0].equalsIgnoreCase(v)) return m[1];
    return v;
  }

  static String filmLight(String v, Random random) {
    v = v == null ? "" : v.trim().toLowerCase(Locale.ROOT);
    if (v.isEmpty()) return null;
    if (v.equals("random")) return FILM_LIGHTS[random.nextInt(FILM_LIGHTS.length)][1];
    for (String[] l : FILM_LIGHTS) if (l[0].equals(v)) return l[1];
    return v;
  }

  /** Posture's list (as Pulsekit's Posture window). */
  static final String[] POSTURES = {"standing straight", "standing with her weight on one leg", "standing with her hands on her hips", "standing with her arms crossed",
      "leaning against a wall", "walking towards the camera", "walking away, looking back", "running", "jumping", "dancing", "sitting on a chair", "sitting on the edge of a bed",
      "sitting cross-legged on the floor", "sitting with her knees pulled up, hugging them", "sitting on her heels", "kneeling", "squatting", "crouching", "lying on her back",
      "lying on her side, head propped on one hand", "lying on her stomach, feet up", "reclining on one elbow", "stretching her arms above her head", "hands behind her head",
      "bending forward", "twisting at the waist, looking over her shoulder", "one knee raised, foot on a step", "arms raised"};

  /** The posture line for one avatar ("Posture: kneeling."), null when not said. */
  static String posture(String[] a, Random random) {
    return posture(a, null, random);
  }

  /** As above; "custom-random": a pose of Pulsekit's Custom poses at random (each avatar its own), the built-in ones without them. */
  static String posture(String[] a, Class<?> pk, Random random) {
    return postureOf(arg(a, "--posture", ""), pk, random);
  }

  static String postureOf(String v0, Class<?> pk, Random random) {
    String v = v0 == null ? "" : v0.trim();
    if (v.isEmpty()) return null;
    if (v.equalsIgnoreCase("custom-random")) {
      List<String> own = new ArrayList<String>();
      try {
        if (pk != null) own = call(pk, "customPoses");
      } catch (Exception ignored) {
        own = new ArrayList<String>();
      }
      v = own.isEmpty() ? POSTURES[random.nextInt(POSTURES.length)] : own.get(random.nextInt(own.size()));
    } else if (v.equalsIgnoreCase("random")) v = POSTURES[random.nextInt(POSTURES.length)];
    else v = v.replaceFirst("(?i)^custom:\\s*", "").trim();
    if (v.isEmpty()) return null;
    return "Posture: " + v.replaceAll("[.\\s]+$", "") + ".";
  }

  /** POV: the picture as the viewer's own eyes see her. */
  static final String POV_LINE = "POV (point of view): the picture as seen through the viewer's own eyes, close to her; she looks into the camera as if at the viewer.";

  static String cameraPart(String[][] choices, String v, Random random) {
    v = v == null ? "" : v.trim().toLowerCase(Locale.ROOT);
    if (v.isEmpty()) return null;
    // (Random: POV not among them, a choice of its own.)
    if (v.equals("random")) return choices[random.nextInt(choices == CAMERA_DIRECTIONS ? choices.length - 3 : choices.length)][1];
    for (String[] c : choices) if (c[0].equals(v)) return c[1];
    // (A word of one: "left" is the left side, "up" above.)
    if (choices == CAMERA_DIRECTIONS && (v.equals("left") || v.equals("right"))) return cameraPart(choices, v + " side", random);
    if (choices == CAMERA_HEIGHTS && (v.equals("up") || v.equals("high"))) return cameraPart(choices, "above", random);
    if (choices == CAMERA_HEIGHTS && (v.equals("down") || v.equals("low"))) return cameraPart(choices, "below", random);
    for (String[] c : choices) if (c[0].contains(v) || v.contains(c[0])) return c[1];
    return "from " + v;
  }

  /** A framing and the camera line, as one Framing text. */
  static String withCamera(String frame, String cam) {
    if (cam == null) return frame;
    if (frame == null || frame.trim().isEmpty()) return cam;
    String f = frame.trim();
    return f + (f.endsWith(".") ? " " : ". ") + cam;
  }

  /** A framing that shows her face most (a portrait, a close-up): what she does asked to show in her face. */
  static boolean faceFraming(String f) {
    return f != null && Pattern.compile("(?i)\\b(?:portrait|close-?up|headshot|head and shoulders|her face|face and|profile)\\b").matcher(f).find();
  }

  /** The request's framing line. */
  static String framingRequest(String f) {
    if (f == null) return FULL_BODY_REQUEST;
    String r = "Framing: " + f.replaceAll("\\s+$", "") + (f.trim().endsWith(".") ? "" : ".") + " Write the Action and Background sections to fit this framing.";
    // A torso close-up: her face out of it, what she does in her body and hands; nothing below her waist.
    if (Pattern.compile("(?i)\\b(?:torso|midriff)\\b").matcher(f).find()) return r + " Show what she does through her body and hands. Describe only what is visible in this framing: no face details, legs, feet, shoes or lower clothing.";
    if (faceFraming(f)) r += " Show what she does mostly through her face: her emotion, expression and gaze, and her hands when near her face. The place is seen behind her, slightly out of focus."
        // (The Character's shoes and the Action's legs pulled the render back to her whole body; a side profile may show all of her.)
        + (Pattern.compile("(?i)\\bprofile\\b").matcher(f).find() && !Pattern.compile("(?i)\\b(?:portrait|close-?up|headshot|head and shoulders)\\b").matcher(f).find() ? ""
            : " Describe only what is visible in this framing: no legs, feet, shoes or lower clothing.");
    return r;
  }

  /** The room kept for the Framing section. */
  static final int FRAMING_ROOM = 260;
  static final String FULL_BODY_REQUEST = "Framing: her whole body in the picture, head to feet.";
  static final String TORSO_LINE = "Torso close-up: her chest and upper body fill the frame, from just below her chin to her waist, zoomed in as close as it goes; "
      + "her face out of the frame or only her chin at the top edge; her skin, clothing and what her hands do in sharp detail.";
  static final String FULL_BODY_LINE = "Her whole body in the picture, head to feet.";
  static final String PORTRAIT_LINE = "A portrait: a close-up of her face and upper body, cropped and zoomed in; what she does shows in her "
      + "expression and emotion; the background behind her slightly out of focus.";

  /** The avatar with its Framing section first (after its title): the render follows a prompt's start most. */
  static String withFraming(String avatar, String f) {
    if (f == null || f.trim().isEmpty()) return avatar;
    String line = "*   **Framing:** " + f.trim() + "\n";
    int nl = avatar.indexOf('\n');
    if (avatar.startsWith("**") && nl > 0) return avatar.substring(0, nl + 1) + line + avatar.substring(nl + 1);
    return line + avatar;
  }

  /** Action type's activities. */
  /**
   * One activity: --sogni_activity is the Activity list ("eating; !cooking; my own": "!" not ticked; one picked of the ticked), a
   * single one ("eating"), or empty / "random" (SOGNI_ACTIVITIES).
   */
  static String activity(String v, Random random) {
    v = v == null ? "" : v.trim();
    if (v.isEmpty() || v.equalsIgnoreCase("random")) return SOGNI_ACTIVITIES[random.nextInt(SOGNI_ACTIVITIES.length)];
    if (!v.contains(";") && !v.startsWith("!")) return v;
    List<String> on = new ArrayList<String>();
    for (String t : v.split(";")) {
      String x = t.trim();
      if (!x.isEmpty() && !x.startsWith("!")) on.add(x);
    }
    return on.isEmpty() ? SOGNI_ACTIVITIES[random.nextInt(SOGNI_ACTIVITIES.length)] : on.get(random.nextInt(on.size()));
  }

  static final String[] SOGNI_ACTIVITIES = {"eating", "drinking coffee", "reading a book", "singing", "playing cards", "playing chess", "playing a ball game", "enjoying the sun", "watching TV", "cooking", "dancing", "working on a laptop", "painting", "playing a musical instrument", "talking on the phone", "taking a selfie", "shopping", "gardening", "doing yoga", "swimming", "walking", "resting", "writing", "listening to music"};

  /** Background type's places: {name, I(ndoors) or O(utdoors), C(ity), K (countryside) or B (both)}. */
  static final String[][] SCENES = {{"forest", "O", "K"}, {"meadow", "O", "K"}, {"sea", "O", "B"}, {"beach", "O", "B"}, {"lake", "O", "K"}, {"river", "O", "B"}, {"mountains", "O", "K"}, {"field", "O", "K"}, {"village street", "O", "K"}, {"farmyard", "O", "K"}, {"city center", "O", "C"}, {"city street", "O", "C"}, {"city park", "O", "C"}, {"rooftop", "O", "C"}, {"harbour", "O", "C"}, {"shopping mall", "I", "C"}, {"museum", "I", "C"}, {"hotel room", "I", "C"}, {"hotel lobby", "I", "C"}, {"cafe", "I", "C"}, {"restaurant", "I", "C"}, {"office", "I", "C"}, {"gym", "I", "C"}, {"library", "I", "C"}, {"train station", "I", "C"}, {"living room", "I", "B"}, {"bedroom", "I", "B"}, {"kitchen", "I", "B"}, {"bathroom", "I", "B"}, {"cabin", "I", "K"}, {"barn", "I", "K"}, {"greenhouse", "I", "B"}};

  /**
   * Background type: the place Sogni's background is in. `place` one of SCENES (or "nature": any outdoor countryside one), else
   * one at random among those that fit `io` (indoors, outdoors) and `area` (city, countryside); "" when nothing is set.
   */
  static String scene(String io, String area, String place, Random random) {
    String pl = place == null ? "" : place.trim().toLowerCase(Locale.ROOT);
    if (!pl.isEmpty() && !pl.equals("random") && !pl.equals("nature")) return pl;
    String i = io == null ? "" : io.trim().toLowerCase(Locale.ROOT), c = area == null ? "" : area.trim().toLowerCase(Locale.ROOT);
    // (Nature: its own places, no village street or farmyard.)
    if (pl.equals("nature")) {
      String[] nature = {"forest", "meadow", "sea", "beach", "lake", "river", "mountains", "field"};
      return nature[random.nextInt(nature.length)];
    }
    List<String> fit = new ArrayList<String>();
    for (String[] sc : SCENES) {
      if (i.startsWith("in") && !sc[1].equals("I") || i.startsWith("out") && !sc[1].equals("O")) continue;
      if (c.startsWith("city") && sc[2].equals("K") || c.startsWith("country") && sc[2].equals("C")) continue;
      fit.add(sc[0]);
    }
    return fit.isEmpty() ? "" : fit.get(random.nextInt(fit.size()));
  }

  /** "20-45" (or "30"): the ages Sogni's characters are given, evenly; empty or not understood: 19-50. */
  static int[] sogniAges(String spec) {
    java.util.regex.Matcher m = Pattern.compile("(\\d{1,3})(?:\\s*(?:-|\u2013|to|\\.\\.)\\s*(\\d{1,3}))?").matcher(spec == null ? "" : spec);
    if (!m.find()) return new int[] {19, 50};
    int lo = Integer.parseInt(m.group(1)), hi = m.group(2) == null ? lo : Integer.parseInt(m.group(2));
    if (lo > hi) {
      int t = lo;
      lo = hi;
      hi = t;
    }
    // (Adults only.)
    lo = Math.max(18, lo);
    hi = Math.max(lo, Math.min(99, hi));
    return new int[] {lo, hi};
  }
  static final String SOGNI_DEFAULT = "Invent a completely random adult woman in a random situation and describe her as a precise, detailed prompt for a "
      + "photorealistic picture. Write exactly three sections, each under its heading:\n"
      + "**Character:** her looks only: age, ethnicity, face shape, eyes, nose, lips, eyebrows, skin, hair, body, clothing and accessories, "
      + "with precise colours, materials and styles.\n"
      + "**Action:** only what she does and her pose: her body, arms, hands, legs, head and gaze.\n"
      + "**Background:** only the place around her, without mentioning her: the location, the objects and surfaces there, the weather "
      + "or time of day, and the light.\n"
      + "Use concrete words, no metaphors. One woman only, with no contradictions. Choose everything at random: her looks, the "
      + "situation and the place can be ordinary or not, just different each time. Write only the three sections: no introduction, notes or questions.";
  /** Places and actions a request suggests (Sogni answers alike when asked the same: each request a different start). */
  static final String[] SOGNI_PLACES = {"a rooftop terrace at dusk", "a busy street market", "a quiet library", "a beach at sunrise", "a snowy mountain cabin",
      "a neon-lit city street at night", "a sunlit kitchen", "a forest path", "an art studio", "a train compartment", "a café by the window", "a garden in bloom",
      "a hotel room", "a desert road", "a lakeside dock", "a gym", "a concert backstage", "a vineyard", "an old European square", "a modern office",
      "a bedroom in the morning", "a rainy bus stop", "a sailing boat", "a botanical greenhouse", "a bookshop", "a dance studio", "a hot spring", "a city park in autumn"};
  static final String[] SOGNI_ACTIONS = {"reading", "laughing with someone off-frame", "stretching", "dancing", "drinking coffee", "looking at her phone",
      "walking towards the camera", "sitting cross-legged", "leaning on a railing", "fixing her hair", "painting", "playing a guitar", "lying on her side",
      "kneeling", "looking over her shoulder", "holding an umbrella", "cooking", "taking a photo", "resting her chin on her hand", "running",
      "sitting on the floor", "trying on clothes", "writing in a notebook", "smiling at the camera"};

  /** Pulsekit's way in for Sogni writes them's requests (Mode's framings), or null. */
  static Class<?> sogniPk;

  /** Add after: the last request's Custom action and Additional text ("action\t...", "extra\t..." lines), for its .after file. */
  static String lastAfter = "";

  /** One character's request: the prompt, then her seeds (ethnicity, face, place, action, the custom action). */
  static String sogniRequest(String[] a, Random random) {
    String prompt = arg(a, SOGNI_PROMPT, "").replace("\r", "").trim();
    StringBuilder sb = new StringBuilder(prompt.isEmpty() ? SOGNI_DEFAULT : prompt);
    // (A number of its own: the same request ten times was answered much alike.)
    sb.append("\n\nRandom number for this one: ").append(10000 + random.nextInt(90000)).append(" (let it change your choices).");
    // Her age picked here, evenly in Sogni's age range (left to Sogni, "unlike a typical answer" made nearly all of them 57 or 58).
    // (The framing picked first: its line in the request below, and in the avatar once the answer is back.)
    String frame = framing(a, sogniPk, random);
    // A close zoom: its own close-up as the framing (a Full body framing said first won over it).
    a = zoomPicked(a, random);
    String zf = zoomFraming(a);
    if (zf != null) frame = zf;
    int[] ages = sogniAges(arg(a, SOGNI_AGE, ""));
    sb.append("\nHer age: ").append(ages[0] + random.nextInt(ages[1] - ages[0] + 1)).append(" years.");
    // Ethnicity: picked here too (left to Sogni, nine in ten were Asian): from Ethnicity mix (Random ethnicity's weights, else each
    // as likely), one named, or Sogni's own choice. (Seeds: in its own lines below.)
    String eth = arg(a, "--sogni_ethnicity", "").trim();
    // Pulsekit chooses ethnicity and hair colour: both picked here, Sogni told them (Sogni chooses no more).
    boolean pkChooses = has(a, "--pk_chooses");
    List<String> tags = new ArrayList<String>();
    String herEthnicity = null;
    if (!has(a, "--sogni_seeds") && (!eth.equalsIgnoreCase("sogni") || pkChooses)) {
      herEthnicity = eth.isEmpty() || eth.equalsIgnoreCase("sogni") ? pickEthnicity(ethnicityMix(has(a, "--random_ethnicity") ? arg(a, "--ethnicity_mix", "") : ""), random) : eth;
      sb.append("\nHer ethnicity: ").append(withHeritage(herEthnicity, random)).append(".");
      String varied = variedFace(herEthnicity);
      if (varied != null) sb.append(" ").append(varied);
      tags.add(capital(herEthnicity));
    }
    if (pkChooses && !has(a, "--sogni_seeds")) {
      String hair = pickHair(arg(a, "--hair_mix", ""), herEthnicity, has(a, "--fit_ethnicity"), random);
      if (hair != null) sb.append("\nHer hair colour: ").append(hair).append(".");
      String cut = hairCut(arg(a, "--hair_length", ""), arg(a, "--hair_style", ""), random);
      if (cut != null) sb.append("\nHer hair: ").append(cut).append(".");
      String body = BODY_TYPES[random.nextInt(BODY_TYPES.length)];
      sb.append("\nHer body type: ").append(body).append(".");
      String skin = pickSkin(herEthnicity, random);
      sb.append("\nHer skin: ").append(skin).append(".");
      tags.add(capital(skin));
      String eyes = pickEyes(herEthnicity, random);
      sb.append("\nHer eyes: ").append(eyes).append(".");
      tags.add(capital(eyes) + " eyes");
      String lips = pickLips(a, random), shadow = pickEyeshadow(a, random);
      sb.append("\nHer lips: ").append(lips).append(".");
      tags.add(capital(lips));
      sb.append("\nHer eyelids: ").append(shadow == null ? "no eyeshadow" : shadow).append(".");
      if (shadow != null) tags.add(capital(shadow));
      String nails = pickNails(a, random), rings = pickRings(random), bracelet = pickBracelet(random);
      sb.append("\nHer nails: ").append(nails).append(".");
      tags.add(nailTag(nails));
      sb.append("\nOn her fingers: ").append(rings == null ? "no rings" : rings).append(". On her wrist: ").append(bracelet == null ? "no bracelet" : bracelet).append(".");
      if (rings != null) tags.add("Rings");
      if (bracelet != null) tags.add("Bracelet");
      String earrings = pickEarrings(random), necklace = pickNecklace(random);
      sb.append("\nIn her ears: ").append(earrings == null ? "no earrings" : earrings).append(". Around her neck: ").append(necklace == null ? "no necklace" : necklace).append(".");
      if (earrings != null) tags.add("Earrings");
      if (necklace != null) tags.add("Necklace");
      if (hair != null) tags.add(capital(hair) + " hair");
      if (cut != null) tags.add(styleTag(cut));
      tags.add(capital(body));
    }
    // Random glasses: some of them wear glasses (or sunglasses).
    String specs = glasses(a, random);
    if (specs != null && !has(a, "--sogni_seeds")) sb.append("\nShe wears ").append(specs).append(".");
    if (specs != null) tags.add(specs.contains("sunglasses") ? "Sunglasses" : "Glasses");
    // Expression: her face's emotion (one of the list, random, or her own words).
    String feel = expression(a, random);
    if (feel != null && !has(a, "--sogni_seeds")) sb.append("\nHer facial expression and emotion: ").append(feel).append(".");
    if (feel != null) tags.add(lastExpressionName);
    // Makeup: from none to strong full glam, or a style.
    String paint = makeup(arg(a, "--makeup", ""), random);
    if (paint != null && !has(a, "--sogni_seeds")) sb.append("\nHer makeup: ").append(paint).append(".");
    if (paint != null) tags.add(lastMakeupName.equals("No makeup") ? "No makeup" : lastMakeupName + " makeup");
    // Pulsekit chooses her face: a random face of her own, Sogni writes the rest of her.
    if (has(a, "--pk_face") && !has(a, "--sogni_seeds"))
      sb.append("\nHer face: ").append(faceOnly(random)).append(". Describe her face like this; her body, clothing and the rest are yours to write.");
    String[] custom = has(a, "--custom_action") ? customActions(arg(a, "--custom_actions", "")) : null;
    customUsed = 0;
    String own = custom == null ? "" : withCustom("", custom, random).trim();
    String extra = additional(a, random);
    // Custom action and Additional text: in the avatar's text whatever Sogni writes (Pulsekit adds them to its answer once it is
    // back, from the .after, unless the answer has them already). Add after: not asked of Sogni at all.
    lastAfter = (own.isEmpty() ? "" : "action\t" + own.replace("\n", " ") + "\n") + (extra.isEmpty() ? "" : "extra\t" + extra.replace("\n", " ") + "\n");
    if (has(a, "--sogni_add_after")) {
      // Which: both (default), the Custom action only, or the Additional text only (the other asked of Sogni).
      String what = arg(a, "--sogni_add_after_what", "both").trim().toLowerCase(Locale.ROOT);
      if (!what.equals("extra")) own = "";
      if (!what.equals("action")) extra = "";
    }
    // Portrait: its Framing section put first in the avatar once Sogni's answer is back (the answer has none: the render was not told).
    String pose = posture(a, sogniPk, random);
    String cam = camera(a, random);
    String frameCam = withCamera(withCamera(frame, pose), cam);
    if (frameCam != null) lastAfter += "frame\t" + frameCam.replace("\n", " ") + "\n";
    // Art style: Sogni writes her for it; the avatar's text starts with it (Pulsekit puts it first, from the .after).
    String art = artStyle(arg(a, "--art_style", ""), random);
    if (art != null) {
      sb.append("\nHer picture's style: ").append(art).append(". Describe her and the place as they look in that style.");
      lastAfter += "style\t" + art + "\n";
      tags.add(0, lastArtName);
    }
    // Woman role: her profession or fantasy role (a group of its own too).
    String herRole = womanRole(a, random);
    if (herRole != null) tags.add(capital(herRole.replaceFirst("^(?:an?|the)\\s+", "")));
    // Into groups by trait: Pulsekit puts the avatar into a group of each (from the .after).
    if (has(a, "--trait_groups") && !tags.isEmpty() && !has(a, "--sogni_seeds")) lastAfter += "groups\t" + String.join("; ", tags) + "\n";
    // Action type: what she does picked here (its activity, alone or with someone), Sogni describing it its own way.
    if (has(a, "--sogni_action")) {
      String act = activity(arg(a, "--sogni_activity", ""), random);
      String with = arg(a, "--sogni_company", "").trim().toLowerCase(Locale.ROOT);
      if (with.isEmpty()) with = random.nextBoolean() ? "alone" : "with someone";
      boolean withSomeone = with.startsWith("with");
      String ownNow = own.isEmpty() ? (lastAfter.contains("action\t") ? lastAfter.replaceAll("(?s).*?action\t([^\n]*).*", "$1") : "") : own;
      // Her main action said plainly and first in its line: it was one line among many, lost in the answer (and the picture).
      sb.append("\nHER MAIN ACTION (the most important part of the Action section, clearly visible in the picture): she is ").append(act)
          .append(withSomeone ? ", with someone (the other person in the Action section, she stays the one described)" : ", alone");
      // (Custom action too: in the same line, both done. A second "What she does" line was taken for the only one: no activity.)
      // (Add after: the custom action not asked of Sogni, only put in the avatar.)
      if (!own.isEmpty()) sb.append("; and while doing it: ").append(own.replaceAll("[.\\s]+$", ""));
      sb.append(". Write the Action section around it.");
      // In the avatar too, first (after Style and Framing): "What she does: eating, alone; and ...".
      String line = capital(act) + (withSomeone ? ", with someone" : ", alone") + (ownNow.isEmpty() ? "" : "; " + ownNow.replaceAll("[.\\s]+$", "")) + ".";
      lastAfter = lastAfter.replaceAll("(?m)^action\t[^\n]*\n", "") + "action\t" + line + "\n";
      own = "";
    }
    // Blend with other: the picture Pulsekit attaches, its person mixed into this character (Sogni sees it with the request).
    if (has(a, "--blend_other") && !arg(a, "--blend_file", "").trim().isEmpty()) {
      sb.append("\n").append(blendLine(arg(a, "--blend_mix", "")));
      // Into a group of its own, Blended (Pulsekit puts it there, from the .after).
      lastAfter += "groups\t" + BLENDED_GROUP + "\n";
    }
    // Woman role: what it brings with it.
    if (herRole != null) sb.append("\nHer role: ").append(herRole).append(". Let her role shape her appearance, her clothing, what she holds, the things in the scene and the place.");
    // Avoid list: what to avoid, and natural people asked for.
    String avoidLine = avoidList(a);
    if (avoidLine != null) sb.append("\n").append(avoidLine);
    // Mode: the framing picked (a Framing group's), in the request and as the avatar's first section once the answer is back.
    sb.append("\n").append(framingRequest(frame));
    // Camera: where it is around her and how high, the Character, Action and Background seen from there.
    // Posture: her pose, the Action section written with her in it.
    if (pose != null) sb.append(" ").append(pose).append(" Write the Action section with her in this posture.");
    if (cam != null) sb.append(" ").append(cam).append(" Describe her and the place as seen from this camera position.");
    // Background type: the place picked here (Sogni still describes it its own way).
    String sceneWhere = "";
    if (has(a, "--sogni_scene")) {
      String where = scene(arg(a, "--sogni_setting", ""), arg(a, "--sogni_area", ""), arg(a, "--sogni_place", ""), random);
      if (!where.isEmpty()) sb.append("\nThe place (her background): ").append(where).append(".");
      // (Something picked, not all left to chance: the film script's note can name it.)
      boolean picked = false;
      for (String k : new String[] {"--sogni_setting", "--sogni_area", "--sogni_place"}) {
        String v = arg(a, k, "").trim().toLowerCase(Locale.ROOT);
        if (!v.isEmpty() && !v.equals("random") && !v.equals("either")) picked = true;
      }
      if (picked) sceneWhere = where;
    }
    // Film script: a short video scene of her asked too, last, in the role picked (Pulsekit keeps it apart from the avatar).
    if (has(a, "--film_script")) {
      String[] fc0 = arg(a, "--film_config", "").split("\\|", 36), fc = new String[36];
      java.util.Arrays.fill(fc, "");
      for (int k = 0; k < fc0.length; k++) fc[k] = fc0[k];
      String role = fc[0].trim().toLowerCase(Locale.ROOT);
      if (role.isEmpty() || role.equals("random") || !FILM_ROLES.containsKey(role)) role = FILM_ROLE_KEYS[random.nextInt(FILM_ROLE_KEYS.length)];
      String len = fc[1].trim().equals("30s") ? "about 30 seconds" : fc[1].trim().equals("1min") ? "about one minute" : "about 10 seconds";
      sb.append("\nThen, as the very last section of your answer, under the heading **Film script:** on its own line, write a short video scene script (")
          .append(len).append(") for this woman, in this place, doing this, in the style of ").append(FILM_ROLES.get(role))
          .append(": the shots in order, the camera and its moves, what she does and says, and the sound.");
      // Shots: how many (1 the default).
      int shots = fc[13].trim().matches("[1-6]") ? Integer.parseInt(fc[13].trim()) : 1;
      sb.append(shots == 1 ? " It is one single shot (Shot 1 only)." : " It has exactly " + shots + " shots (Shot 1 to Shot " + shots + ").");
      if (!fc[2].trim().isEmpty()) sb.append(" ").append(fc[2].trim().replaceAll("[.\\s]+$", "")).append(".");
      // The background picked (Background type) as the script's note too, when something specific was picked.
      if (fc[4].trim().equals("on") && !sceneWhere.isEmpty()) sb.append(" The scene's place: ").append(sceneWhere.replaceAll("[.\\s]+$", "")).append(".");
      // Default framing: the video's framing, back to it after any zoom in; no zooming outside it when asked.
      String filmFrame = fc[5].trim();
      if (!filmFrame.isEmpty()) {
        sb.append(" The video's default framing: ").append(filmFrame).append("; the shots are in this framing, and after any zoom in the camera returns to it.");
        if (fc[6].trim().equals("on")) sb.append(" No zooming outside its boundaries: no zoom in or out that breaks this framing (nothing of it cut off, nothing wider); the camera may move, the framing stays.");
      }
      // Camera direction and height: where the video's camera is.
      String fd = cameraPart(CAMERA_DIRECTIONS, fc[8], random), fh = cameraPart(CAMERA_HEIGHTS, fc[9], random);
      String fz = cameraPart(CAMERA_ZOOMS, fc[29], random);
      if (fd != null || fh != null || fz != null) {
        List<String> cs = new ArrayList<String>();
        for (String x : new String[] {fd, fh, fz}) if (x != null) cs.add(x);
        sb.append(" The video's camera: ").append(String.join(", ", cs)).append(".");
      }
      // Posture: hers in the video (as --posture: a posture, random, custom:text or custom-random).
      // ("same": the picture's, as her Action section above has her: the video like the picture.)
      if (fc[10].trim().equalsIgnoreCase("same")) {
        sb.append(" Her posture in the video: the same as in the picture described above");
        if (pose != null) sb.append(" (").append(pose.replaceFirst("^Posture:\\s*", "").replaceAll("[.\\s]+$", "")).append(")");
        sb.append("; she starts in it and keeps it.");
      } else {
        String fp = postureOf(fc[10], sogniPk, random);
        if (fp != null) sb.append(" Her posture in the video: ").append(fp.replaceFirst("^Posture:\\s*", ""));
      }
      // Same action as the picture: what she does in the video is what the Action section above says.
      if (fc[12].trim().equals("on")) sb.append(" Her action in the video: the same as in your Action section above, so the video matches the picture; nothing else added.");
      // Camera movement: how the camera moves in the video.
      String fm = filmMove(fc[16], random);
      if (fm != null) sb.append(" The camera's movement: ").append(fm).append(".");
      // From halfway: the camera's second direction and movement (the first half with those above).
      // (Camera height 2 "same": camera 1's height kept, said only with a change of direction or movement.)
      boolean sameH = fc[28].trim().equals("same");
      String fd2 = cameraPart(CAMERA_DIRECTIONS, fc[23], random), fm2 = filmMove(fc[24], random), fh2 = sameH ? null : cameraPart(CAMERA_HEIGHTS, fc[28], random);
      if (sameH && (fd2 != null || fm2 != null)) fh2 = fh != null ? fh + " (the same height as before)" : "the same height as before";
      // Zoom 2: "same" camera 1's zoom kept (said with another change), else its own.
      boolean sameZ = fc[30].trim().equals("same");
      String fz2 = sameZ ? null : cameraPart(CAMERA_ZOOMS, fc[30], random);
      if (fz2 != null) fh2 = fh2 == null ? "now " + fz2 : fh2 + ", now " + fz2;
      else if (sameZ && (fd2 != null || fm2 != null || fh2 != null) && fz != null) fh2 = (fh2 == null ? "" : fh2 + ", ") + "the same zoom as before";
      if (fd2 != null || fm2 != null || fh2 != null) {
        sb.append(" Halfway through the video, the camera changes");
        String sep = ": ";
        if (fd2 != null) {
          sb.append(sep).append("it moves round to film her ").append(fd2);
          sep = ", ";
        }
        if (fh2 != null) {
          sb.append(sep).append(fh2.startsWith("now ") || fh2.startsWith("the same zoom") ? "" : "its height ").append(fh2);
          sep = ", ";
        }
        if (fm2 != null) sb.append(fd2 != null || fh2 != null ? ", then " : ": ").append(fm2);
        sb.append("; before that, the camera direction, height and movement above.");
      }
      // Lighting: the video's light.
      String fl = filmLight(fc[11], random);
      if (fl != null) sb.append(" The video's lighting: ").append(fl).append(".");
      // Scene mood and intensity: how it feels and how far it goes.
      String fmood = filmPick(FILM_MOODS, fc[26], random), fint = filmPick(FILM_INTENSITIES, fc[27], random);
      if (fmood != null) sb.append(" The scene's mood: ").append(fmood).append(".");
      if (fint != null) sb.append(" The scene's intensity: ").append(fint).append(".");
      // No speech: nothing said aloud, only the other sounds.
      // Her line of dialogue (ticked, with a text): said word for word; with No speech, the only words said.
      String say = fc[31].trim().equals("on") ? fc[32].trim().replaceAll("^[\"\u201c\u201d']+|[\"\u201c\u201d']+$", "").trim() : "";
      if (!say.isEmpty()) sb.append(" Her line of dialogue: at a fitting moment in the scene she says aloud, word for word, exactly: \"").append(say)
          .append("\" (her spoken line in the script, unchanged).");
      // The co-actor's line (ticked, with a text): the other person's, said word for word.
      String say2 = fc[33].trim().equals("on") ? fc[34].trim().replaceAll("^[\"\u201c\u201d']+|[\"\u201c\u201d']+$", "").trim() : "";
      if (!say2.isEmpty()) sb.append(" Her co-actor's line of dialogue: at a fitting moment the other person in the scene (her co-actor, with her in it) says aloud, word for word, exactly: \"")
          .append(say2).append("\" (their spoken line in the script, unchanged).");
      boolean both = !say.isEmpty() && !say2.isEmpty();
      if (say.isEmpty()) say = say2;
      if (fc[25].trim().equals("on")) sb.append(say.isEmpty() ? " No speech: nobody says anything aloud (no dialogue, no voice-over); only the other sounds: breathing, the place, movement, music."
          : " No other speech: apart from the line" + (both ? "s" : "") + " above, nobody says anything aloud (no other dialogue, no voice-over); only the other sounds.");
      // Avoid list: in the video's script too.
      String avoidFilm = avoidList(a);
      if (avoidFilm != null) sb.append(" In the script too: ").append(avoidFilm);
      // NSFW project: the script written for an adult video.
      if (fc[7].trim().equals("on")) sb.append(" This is an NSFW project: the script is for an adult video, and it may be sensual and explicit.");
      lastAfter += "film\t" + FILM_ROLE_NAMES.get(role) + "\n";
      // Custom additional text 1 and 2: of the Custom action text this avatar was given (Pulsekit puts it after the script).
      StringBuilder fa = new StringBuilder();
      if ((customUsed == 1 || customUsed == 3) && fc[19].trim().equals("on") && !fc[20].trim().isEmpty()) fa.append(fc[20].trim());
      if ((customUsed == 2 || customUsed == 3) && fc[21].trim().equals("on") && !fc[22].trim().isEmpty()) fa.append(fa.length() == 0 ? "" : " ").append(fc[22].trim());
      if (fa.length() > 0) lastAfter += "filmadd\t" + fa.toString().replace("\n", " ") + "\n";
    }
    // Seeds only when asked (Sogni's seeds): else everything Sogni's own choice, new words for the word lists to learn.
    if (!has(a, "--sogni_seeds")) {
      if (!own.isEmpty()) sb.append("\nWhat she does: ").append(own);
      if (!extra.isEmpty()) sb.append("\nAlso: ").append(extra);
      return sb.append('\n').toString();
    }
    sb.append("\n\nFor this woman:");
    String ethnicity = pickEthnicity(ethnicityMix(has(a, "--random_ethnicity") ? arg(a, "--ethnicity_mix", "") : ""), random);
    sb.append("\n- Ethnicity: ").append(ethnicity == null ? null : withHeritage(ethnicity, random));
    String varied2 = variedFace(ethnicity);
    if (varied2 != null) sb.append(" (").append(varied2.replaceAll("\\.$", "")).append(")");
    if (pkChooses) {
      String hair = pickHair(arg(a, "--hair_mix", ""), ethnicity, has(a, "--fit_ethnicity"), random);
      if (hair != null) sb.append("\n- Hair colour: ").append(hair);
      String cut2 = hairCut(arg(a, "--hair_length", ""), arg(a, "--hair_style", ""), random);
      if (cut2 != null) sb.append("\n- Hair: ").append(cut2);
      String body2 = BODY_TYPES[random.nextInt(BODY_TYPES.length)];
      sb.append("\n- Body type: ").append(body2);
      String skin2 = pickSkin(ethnicity, random);
      sb.append("\n- Skin: ").append(skin2);
      tags.add(capital(skin2));
      String eyes2 = pickEyes(ethnicity, random);
      sb.append("\n- Eyes: ").append(eyes2);
      tags.add(capital(eyes2) + " eyes");
      String lips2 = pickLips(a, random), shadow2 = pickEyeshadow(a, random);
      sb.append("\n- Lips: ").append(lips2);
      tags.add(capital(lips2));
      sb.append("\n- Eyelids: ").append(shadow2 == null ? "no eyeshadow" : shadow2);
      if (shadow2 != null) tags.add(capital(shadow2));
      String nails2 = pickNails(a, random), rings2 = pickRings(random), bracelet2 = pickBracelet(random);
      sb.append("\n- Nails: ").append(nails2);
      tags.add(nailTag(nails2));
      sb.append("\n- Rings: ").append(rings2 == null ? "none" : rings2).append("; bracelet: ").append(bracelet2 == null ? "none" : bracelet2);
      if (rings2 != null) tags.add("Rings");
      if (bracelet2 != null) tags.add("Bracelet");
      String earrings2 = pickEarrings(random), necklace2 = pickNecklace(random);
      sb.append("\n- Earrings: ").append(earrings2 == null ? "none" : earrings2).append("; necklace: ").append(necklace2 == null ? "none" : necklace2);
      if (earrings2 != null) tags.add("Earrings");
      if (necklace2 != null) tags.add("Necklace");
      if (hair != null) tags.add(capital(hair) + " hair");
      if (cut2 != null) tags.add(styleTag(cut2));
      tags.add(capital(body2));
    }
    if (ethnicity != null) tags.add(capital(ethnicity));
    String role2 = womanRole(a, random);
    if (role2 != null) {
      sb.append("\n- Her role: ").append(role2).append(" (it shapes her appearance, clothing, what she holds, the scene and the place)");
      tags.add(capital(role2.replaceFirst("^(?:an?|the)\\s+", "")));
    }
    if (has(a, "--trait_groups") && !tags.isEmpty()) lastAfter += "groups\t" + String.join("; ", tags) + "\n";
    if (has(a, "--pk_face") && !has(a, "--distinct_faces")) sb.append("\n- Her face: ").append(faceOnly(random));
    if (specs != null) sb.append("\n- She wears: ").append(specs);
    if (paint != null) sb.append("\n- Her makeup: ").append(paint);
    if (feel != null) sb.append("\n- Her expression: ").append(feel);
    if (has(a, "--distinct_faces")) sb.append("\n- Her face: ").append(randomFace(random, ethnicity).replaceAll("^\\*+\\s*", "").replace("**", ""));
    sb.append("\n- Place: ").append(SOGNI_PLACES[random.nextInt(SOGNI_PLACES.length)]);
    if (!own.isEmpty()) sb.append("\n- What she does: ").append(own);
    else sb.append("\n- What she does: ").append(SOGNI_ACTIONS[random.nextInt(SOGNI_ACTIONS.length)]);
    if (!extra.isEmpty()) sb.append("\n- Also: ").append(extra);
    return sb.append('\n').toString();
  }

  /** Sogni writes them: Count requests written (Sogni_Request_<date>_<n>.txt); Pulsekit then asks SogniChat each in one run. */
  static int sogniRequests(String[] a, int count, Random random) throws Exception {
    String work = System.getProperty("pulsekit.work");
    File out = work != null && work.length() > 0 ? new File(work) : new File(arg(a, "--outdir", ".").trim().isEmpty() ? "." : arg(a, "--outdir", ".").trim());
    if (!out.isDirectory() && !out.mkdirs()) {
      System.out.println("Failed: could not make " + out.getPath());
      return 1;
    }
    String stamp = new java.text.SimpleDateFormat("yyMMdd_HHmmss", Locale.ROOT).format(new java.util.Date());
    customTurn = 0;
    sogniPk = groups();
    int n = Math.min(count, 500);
    for (int i = 1; i <= n; i++) {
      FileOutputStream fo = new FileOutputStream(new File(out, "Sogni_Request_" + stamp + "_" + i + ".prompt"));
      try {
        fo.write(sogniRequest(a, random).getBytes(StandardCharsets.UTF_8));
      } finally {
        fo.close();
      }
      if (!lastAfter.isEmpty()) {
        FileOutputStream af = new FileOutputStream(new File(out, "Sogni_Request_" + stamp + "_" + i + ".after"));
        try {
          af.write(lastAfter.getBytes(StandardCharsets.UTF_8));
        } finally {
          af.close();
        }
      }
    }
    System.out.println("Sogni writes them: " + n + " request" + (n == 1 ? "" : "s") + " written; SogniChat asks Sogni each (its Params: model, word lists, groups) and sorts the answers");
    System.out.println("Succeeded: " + n + " Sogni request" + (n == 1 ? "" : "s"));
    return 0;
  }

  static int run(String[] a) throws Exception {
    if (has(a, "--help") || has(a, "-h")) {
      System.out.println(USAGE);
      return 0;
    }
    String from = arg(a, "--from_program", "SogniPadd").trim();
    if (from.isEmpty()) from = "SogniPadd";
    String include = arg(a, "--groups", ""), exclude = arg(a, "--exclude_groups", EXCLUDED);
    // (Empty, or the old default as saved in Params before Unsorted backgrounds was added to it: the default.)
    if (exclude.trim().isEmpty() || exclude.trim().equals("Chat nassut; Uudet; Random; Random avatars")) exclude = EXCLUDED;
    if (exclude.trim().equalsIgnoreCase("none")) exclude = "";
    String inputDir = arg(a, "--text_dir", "").trim();
    String textZip = arg(a, "--text_zip", "").trim();
    boolean untilStop = has(a, "--until_stop"), noGroup = has(a, "--no_group");
    int count = 10;
    try {
      count = Math.max(1, Integer.parseInt(arg(a, "--count", "10").trim()));
    } catch (NumberFormatException ex) {
      System.out.println("--count: not a number (" + arg(a, "--count", "") + "), 10 made");
    }
    double pause = untilStop ? 2 : 0;
    try {
      String p = arg(a, "--pause", "").trim();
      if (p.length() > 0) pause = Math.max(0, Double.parseDouble(p));
    } catch (NumberFormatException ex) {
      System.out.println("--pause: not a number, " + pause + " s");
    }
    boolean always = has(a, "--every_section");
    Set<Integer> used = new HashSet<Integer>();
    // Additional text: written last in each avatar, after the random sections (both texts: the room for them both kept).
    String extra = additional(a, null);
    int maxChars = 2500;
    try {
      String m = arg(a, "--max_chars", "").trim();
      if (m.length() > 0) maxChars = Math.max(0, Integer.parseInt(m));
    } catch (NumberFormatException ex) {
      System.out.println("--max_chars: not a number, " + maxChars);
    }
    String toProgram = arg(a, "--to_program", "Avatar_Randomizer").trim(), toGroup = arg(a, "--to_group", "Random avatars").trim();
    if (toProgram.isEmpty()) toProgram = "Avatar_Randomizer";
    if (toGroup.isEmpty()) toGroup = "Random avatars";
    String seed = arg(a, "--seed", "").trim();
    Random random = new Random();
    if (seed.length() > 0) {
      try {
        random = new Random(Long.parseLong(seed));
      } catch (NumberFormatException ex) {
        random = new Random(seed.hashCode());
      }
    }

    // Sogni writes them: a request for each character (the prompt and her seeds), no texts read; Pulsekit asks SogniChat.
    if (has(a, SOGNI_WRITES)) return sogniRequests(a, count, random);

    // The avatar texts: a folder's, else the program's groups.
    Class<?> pk = groups();
    List<String> raw = new ArrayList<String>();
    String source;
    if (textZip.length() > 0) {
      File zf = new File(localPath(textZip));
      if (!zf.isFile()) {
        System.out.println("Failed: " + textZip + " is not a file");
        return 2;
      }
      // In Pulsekit: a whole answer's avatar part (its background and the photo's words out), Auto-exclude's sentences out.
      Method clean = null;
      if (pk != null) {
        try {
          clean = pk.getMethod("avatarText", String.class);
        } catch (Exception ex) {
          try {
            clean = pk.getMethod("clean", String.class);
          } catch (Exception ex2) {
            clean = null;
          }
        }
      }
      // (One answer is in many groups, "Almond eyes" and "20-30": read once, by its text.)
      Set<String> answers = new HashSet<String>();
      int twice = 0, made0 = 0;
      List<String> bodies = new ArrayList<String>();
      Set<String> only = new HashSet<String>(), without = new HashSet<String>();
      for (String g : list(include)) only.add(g.toLowerCase(Locale.ROOT));
      for (String g : list(exclude)) without.add(g.toLowerCase(Locale.ROOT));
      Set<String> groupsRead = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
      java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(new java.io.FileInputStream(zf));
      try {
        for (java.util.zip.ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry()) {
          String name = e.getName();
          if (e.isDirectory() || !name.toLowerCase(Locale.ROOT).endsWith(".txt")) continue;
          int slash = name.lastIndexOf('/');
          String group = slash > 0 ? name.substring(name.lastIndexOf('/', slash - 1) + 1, slash) : "";
          String low = group.toLowerCase(Locale.ROOT);
          if (!only.isEmpty() && !only.contains(low) || only.isEmpty() && without.contains(low)) continue;
          java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
          byte[] buf = new byte[8192];
          for (int r; (r = z.read(buf)) > 0; ) b.write(buf, 0, r);
          groupsRead.add(group.isEmpty() ? "(no group)" : group);
          String body = new String(b.toByteArray(), StandardCharsets.UTF_8);
          if (!answers.add(body.replaceAll("\\s+", " ").trim())) {
            twice++;
            continue;
          }
          // (An avatar this program made, in another group too: not a source again.)
          if (body.trim().startsWith("**" + TITLE + "**")) {
            made0++;
            continue;
          }
          bodies.add(unflatten(body));
        }
      } finally {
        z.close();
      }
      // Each text's avatar part (a few ms each: thousands of answers), on every processor at once, in the zip's order.
      final Method cleaner = clean;
      final String[] made = new String[bodies.size()];
      final List<String> src = bodies;
      int threads = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors()));
      java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(threads);
      final java.util.concurrent.atomic.AtomicInteger next = new java.util.concurrent.atomic.AtomicInteger();
      final Exception[] failed = new Exception[1];
      List<java.util.concurrent.Future<?>> jobs = new ArrayList<java.util.concurrent.Future<?>>();
      for (int w = 0; w < threads; w++) jobs.add(pool.submit(new Runnable() {
        public void run() {
          for (int i; (i = next.getAndIncrement()) < src.size(); ) {
            if (Thread.currentThread().isInterrupted()) return;
            try {
              made[i] = cleaner == null ? src.get(i) : String.valueOf(cleaner.invoke(null, src.get(i)));
            } catch (Exception ex) {
              failed[0] = ex;
              made[i] = src.get(i);
            }
          }
        }
      }));
      try {
        for (java.util.concurrent.Future<?> j : jobs) j.get();
      } catch (InterruptedException ex) {
        pool.shutdownNow();
        System.out.println("Failed: stopped while reading the zip");
        return 1;
      } finally {
        pool.shutdown();
      }
      int noAvatar = 0;
      for (String t : made) {
        if (t == null || t.trim().isEmpty()) noAvatar++;
        else raw.add(t);
      }
      if (twice > 0) System.out.println("The same answer in several groups: " + twice + " read once only");
      if (made0 > 0) System.out.println("Avatars made by Avatar_Randomizer before: " + made0 + " left out (not sources again)");
      if (noAvatar > 0) System.out.println("No avatar in " + noAvatar + " text" + (noAvatar == 1 ? "" : "s") + " (a place, a background or lighting only)");
      source = zf.getName() + "'s " + groupsRead.size() + " group" + (groupsRead.size() == 1 ? "" : "s") + (list(include).isEmpty() ? (list(exclude).isEmpty() ? "" : ", without " + list(exclude)) : " " + list(include));
    } else if (inputDir.length() > 0) {
      File d = new File(localPath(inputDir));
      File[] fs = d.isDirectory() ? d.listFiles() : null;
      if (fs == null) {
        System.out.println("Failed: " + inputDir + " is not a folder");
        return 2;
      }
      java.util.Arrays.sort(fs);
      // (In Pulsekit: the Auto-exclude words' sentences left out, as the groups' texts are.)
      Method clean = null;
      if (pk != null) {
        try {
          clean = pk.getMethod("clean", String.class);
        } catch (Exception ex) {
          clean = null;
        }
      }
      for (File f : fs) {
        if (!f.isFile() || !f.getName().toLowerCase(Locale.ROOT).endsWith(".txt")) continue;
        String t = unflatten(new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        if (clean != null) t = String.valueOf(clean.invoke(null, t));
        raw.add(t);
      }
      source = fs.length + " files of " + d.getName();
    } else if (pk != null) {
      String pool = arg(a, "--pool", "2000").trim();
      try {
        raw = call(pk, "texts", from, include, exclude, pool.isEmpty() ? "2000" : pool);
      } catch (NoSuchMethodException old) {
        raw = call(pk, "texts", from, include, exclude);
      }
      source = from + "'s groups" + (list(include).isEmpty() ? "" : " " + list(include)) + (list(exclude).isEmpty() ? "" : ", without " + list(exclude));
    } else {
      System.out.println("Failed: outside Pulsekit give --text_dir (a folder of avatar text files)");
      System.out.println(USAGE);
      return 2;
    }
    WANT.clear();
    WANT.addAll(list(arg(a, "--want", "")));
    List<String> avoid = list(arg(a, "--avoid", ""));
    COHERENT = has(a, "--character_model");
    VARIETY = has(a, "--variety");
    ONE_FACE = !has(a, "--mixed_faces");
    FACE_OF = null;
    USES.clear();
    List<Map<String, String>> texts = new ArrayList<Map<String, String>>();
    int avoided = 0;
    for (String t : raw) {
      Map<String, String> p = properties(t);
      // Avoid: a section's text with one of those words never used.
      for (java.util.Iterator<Map.Entry<String, String>> it = p.entrySet().iterator(); it.hasNext(); ) {
        String v = it.next().getValue();
        for (String x : avoid) {
          if (matches(v, x)) {
            it.remove();
            avoided++;
            break;
          }
        }
      }
      if (!p.isEmpty()) texts.add(p);
    }
    if (texts.size() < 2) {
      System.out.println("Failed: " + texts.size() + " avatar text" + (texts.size() == 1 ? "" : "s") + " with properties in " + source + " (at least 2 needed)");
      return 1;
    }
    // Each property's texts, the most common first.
    Map<String, List<Integer>> having = new LinkedHashMap<String, List<Integer>>();
    Map<String, Integer> counts = new HashMap<String, Integer>();
    for (int i = 0; i < texts.size(); i++) for (String k : texts.get(i).keySet()) {
      List<Integer> l = having.get(k);
      if (l == null) having.put(k, l = new ArrayList<Integer>());
      l.add(Integer.valueOf(i));
      counts.put(k, l.size());
    }
    List<String> order = new ArrayList<String>(having.keySet());
    final Map<String, Integer> cs = counts;
    java.util.Collections.sort(order, new java.util.Comparator<String>() {
      public int compare(String x, String y) {
        return cs.get(y).compareTo(cs.get(x));
      }
    });
    List<String> wanted = list(arg(a, "--sections", ""));
    Set<String> wantedKeys = new HashSet<String>();
    // "!Glasses": a section left out completely (Config's right-hand list), never in an avatar.
    Set<String> excludedKeys = new HashSet<String>();
    for (String w : wanted) {
      if (w.startsWith("!")) {
        if (w.substring(1).trim().length() > 0) excludedKeys.add(key(w.substring(1).trim()));
      } else wantedKeys.add(key(w));
    }
    List<String> chosen = new ArrayList<String>();
    // None picked: a section only a few texts have ("Right", "Window": a place's, in an answer with her in it too) left out.
    int rare = Math.max(3, texts.size() / 1000), rareOut = 0;
    for (String k : order) {
      if (excludedKeys.contains(k)) continue;
      if (wantedKeys.isEmpty() && counts.get(k) < rare) {
        rareOut++;
        continue;
      }
      // None picked: every section the texts have (each in as often as they have it); else those picked.
      if (wantedKeys.isEmpty() || wantedKeys.contains(k)) chosen.add(k);
    }
    if (rareOut > 0) System.out.println("Rare sections: " + rareOut + " in fewer than " + rare + " texts each left out (tick one in Config to use it)");
    if (COHERENT) System.out.println("Character model: each section's text picked to fit the avatar's others (texts sharing their words more likely)");
    if (VARIETY) System.out.println("Variety: a section's text used already in this run less likely");
    System.out.println(ONE_FACE ? "One face: each avatar's face, hair and skin from one answer, a different one for each avatar (Mixed faces: from many)"
        : "Mixed faces: the face's sections from different answers too");
    if (!avoid.isEmpty()) System.out.println("Avoid " + avoid + ": " + avoided + " section text" + (avoided == 1 ? "" : "s") + " left out");
    // General parameters: those no section text has, said and dropped.
    for (java.util.Iterator<String> it = WANT.iterator(); it.hasNext(); ) {
      String term = it.next();
      int found = 0;
      for (String k : chosen) {
        List<Integer> l = having.get(k);
        if (l != null) for (Integer i : l) if (matches(texts.get(i).get(k), term)) found++;
      }
      if (found == 0) {
        System.out.println("Want \"" + term + "\": in no section text of those used (left out)");
        it.remove();
      } else System.out.println("Want \"" + term + "\": " + found + " section text" + (found == 1 ? "" : "s") + " to pick from");
    }
    if (!excludedKeys.isEmpty()) System.out.println("Left out completely: " + excludedKeys.size() + " section" + (excludedKeys.size() == 1 ? "" : "s"));
    // Every ticked section in each avatar: only with sections ticked (none ticked: every section, each as often as the texts have it).
    if (always && wantedKeys.isEmpty()) {
      always = false;
      System.out.println("Every ticked section: no section ticked, so each section is in as often as the texts have it");
    }
    List<String> missing = new ArrayList<String>();
    for (String k : wantedKeys) if (!having.containsKey(k)) missing.add(k);
    System.out.println("Avatar_Randomizer: " + texts.size() + " avatar texts from " + source);
    StringBuilder props = new StringBuilder();
    for (String k : chosen) props.append(props.length() == 0 ? "" : ", ").append(k).append(" (").append(counts.get(k)).append(')');
    String shown = props.toString();
    if (chosen.size() > 40) {
      // (None picked: hundreds of sections; the 40 most common named.)
      StringBuilder top = new StringBuilder();
      for (int i = 0; i < 40; i++) top.append(i == 0 ? "" : ", ").append(chosen.get(i)).append(" (").append(counts.get(chosen.get(i))).append(')');
      shown = chosen.size() + " sections, the most common: " + top + "...";
    }
    System.out.println("Properties: " + (props.length() == 0 ? "none" : shown));
    if (!missing.isEmpty()) System.out.println("Not in any text (left out): " + missing);
    if (chosen.isEmpty()) {
      System.out.println("Failed: none of the properties picked is in the texts");
      return 1;
    }
    if (!extra.isEmpty()) System.out.println("Additional text last in each avatar (" + extra.length() + " characters)");
    if (maxChars > 0) System.out.println("Each avatar at most " + maxChars + " characters (a section's text picked among those that fit)");
    String stopAt = arg(a, "--stop_at_usage", "").trim();
    if (stopAt.matches("\\d+") && Integer.parseInt(stopAt) > 0 && has(a, "--auto_render"))
      System.out.println("Stop at usage: the renders, autosends and chain stop when Sogni's fair-use usage is " + stopAt + "% or over");
    System.out.println(untilStop ? "Making avatars until Stop" + (pause > 0 ? ", one every " + pause + " s" : "") : "Making " + count + " avatar" + (count == 1 ? "" : "s"));

    String work = System.getProperty("pulsekit.work");
    File out = work != null && work.length() > 0 ? new File(work) : new File(arg(a, "--outdir", ".").trim().isEmpty() ? "." : arg(a, "--outdir", ".").trim());
    if (!out.isDirectory() && !out.mkdirs()) {
      System.out.println("Failed: could not make " + out.getPath());
      return 1;
    }
    boolean toGroups = !noGroup && pk != null;
    if (toGroups) pk.getMethod("start").invoke(null);
    // Add random actions: one of the Action table's texts after each avatar's sections.
    List<String> actions = new ArrayList<String>();
    if (has(a, "--random_actions")) {
      if (pk == null) System.out.println("Random actions: no database here (only in Pulsekit): avatars made without actions");
      else {
        boolean read = true;
        try {
          // (Only the Action Collections' groups ticked; "!" ones left out.)
          String ag = arg(a, "--action_groups", "");
          actions = ag.trim().isEmpty() ? call(pk, "actions") : call(pk, "actions", ag);
        } catch (Exception ex) {
          read = false;
          System.out.println("Random actions: the Action table could not be read (" + ex.getMessage() + "): avatars made without actions");
        }
        if (!read) {
          // said above
        } else if (actions.isEmpty()) System.out.println("Random actions: no actions in the database yet (SogniChat's Process actions fills the Action table): avatars made without actions");
        else System.out.println("Random actions: one of the Action table's " + actions.size() + " actions in each avatar");
      }
    }
    // Add random backgrounds: one of the Background table's texts after the action.
    List<String> backgrounds = new ArrayList<String>();
    if (has(a, "--random_backgrounds")) {
      if (pk == null) System.out.println("Random backgrounds: no database here (only in Pulsekit): avatars made without backgrounds");
      else {
        try {
          String bg = arg(a, "--background_groups", "");
          backgrounds = bg.trim().isEmpty() ? call(pk, "backgrounds") : call(pk, "backgrounds", bg);
          if (backgrounds.isEmpty()) System.out.println("Random backgrounds: no backgrounds in those groups (SogniChat's answers fill the Background table): avatars made without backgrounds");
          else System.out.println("Random backgrounds: one of the Background table's " + backgrounds.size() + " backgrounds in each avatar");
        } catch (Exception ex) {
          System.out.println("Random backgrounds: the Background table could not be read (" + ex.getMessage() + "): avatars made without backgrounds");
        }
      }
    }
    String stamp = new java.text.SimpleDateFormat("yyMMdd_HHmmss", Locale.ROOT).format(new java.util.Date());
    int made = 0, grouped = 0, same = 0;
    boolean stopped = false;
    try {
      // (Alternate: each run starts with text 1.)
      customTurn = 0;
      while (untilStop || made < count) {
        if (Thread.currentThread().isInterrupted()) {
          stopped = true;
          break;
        }
        String avatar = null;
        boolean actionFirst = has(a, "--action_first");
        String[] custom = has(a, "--custom_action") ? customActions(arg(a, "--custom_actions", "")) : null;
        boolean distinctFaces = has(a, "--distinct_faces");
        boolean randomEthnicity = has(a, "--random_ethnicity");
        Map<String, Integer> mix = ethnicityMix(arg(a, "--ethnicity_mix", ""));
        // (A draw with no section in it: drawn again.)
        // (The additional text's room kept: it comes last, after the random sections.)
        String action = actions.isEmpty() ? "" : actions.get(random.nextInt(actions.size()));
        // Custom action: her own text(s) before or after the random action (or the action itself when there is none).
        if (custom != null) action = withCustom(action, custom, random);
        String background = backgrounds.isEmpty() ? "" : backgrounds.get(random.nextInt(backgrounds.size()));
        int room = maxChars <= 0 ? 0 : Math.max(200, maxChars - (extra.isEmpty() ? 0 : extra.length() + 1) - (action.isEmpty() ? 0 : action.length() + 2) - (background.isEmpty() ? 0 : background.length() + 2) - (distinctFaces ? FACE_ROOM : randomEthnicity ? 40 : 0) - FRAMING_ROOM);
        for (int tries = 0; avatar == null && tries < 50; tries++) avatar = make(texts, chosen, having, random, room, always, used);
        if (avatar == null) break;
        String ethnicity = randomEthnicity && !namesEthnicity(avatar) ? pickEthnicity(mix, random) : null;
        if (ethnicity != null && has(a, "--fit_ethnicity")) avatar = fitEthnicity(avatar, ethnicity);
        if (distinctFaces) avatar = withFace(avatar, randomFace(random, ethnicity));
        else if (ethnicity != null) avatar = withSection(avatar, "Ethnicity", ethnicity);
        if (!action.isEmpty() && actionFirst) avatar = faceThenAction(avatar, action);
        else if (!action.isEmpty()) avatar = avatar + (avatar.endsWith("\n") ? "" : "\n") + "\n" + action + "\n";
        if (!background.isEmpty()) avatar = avatar + (avatar.endsWith("\n") ? "" : "\n") + "\n" + background + "\n";
        String[] az = zoomPicked(a, random);
        String zoomFrame = zoomFraming(az);
        avatar = withFraming(avatar, withCamera(withCamera(zoomFrame != null ? zoomFrame : framing(az, pk, random), posture(az, pk, random)), camera(az, random)));
        // Art style: first in the avatar's text.
        String artNow = artStyle(arg(a, "--art_style", ""), random);
        if (artNow != null) avatar = "**Style:** " + Character.toUpperCase(artNow.charAt(0)) + artNow.substring(1) + ".\n\n" + avatar;
        String added = additional(a, random);
        if (!added.isEmpty()) avatar = avatar + added + "\n";
        made++;
        String name = "Random_Avatar_" + stamp + "_" + made + ".txt";
        FileOutputStream fo = new FileOutputStream(new File(out, name));
        try {
          fo.write(avatar.getBytes(StandardCharsets.UTF_8));
        } finally {
          fo.close();
        }
        // (Its action told to Pulsekit: the Avatar db keeps it as the avatar's Action, linked to its row.)
        if (!action.isEmpty() && pk != null) {
          try {
            pk.getMethod("actionOf", String.class, String.class).invoke(null, name, action);
          } catch (Exception ignored) {
            // an older Pulsekit: the action stays in the avatar's text only
          }
        }
        String said = "";
        if (toGroups) {
          Method add = pk.getMethod("add", String.class, String.class, String.class, String.class);
          try {
            said = String.valueOf(add.invoke(null, toProgram, toGroup, name, avatar));
          } catch (java.lang.reflect.InvocationTargetException ex) {
            said = "not in the group (" + (ex.getCause() == null ? ex : ex.getCause()) + ")";
          }
          if (said.startsWith("Sent")) grouped++;
          else same++;
        }
        System.out.println(made + ". " + name + (said.isEmpty() ? "" : ": " + said));
        if (pause > 0 && (untilStop || made < count)) {
          try {
            Thread.sleep((long) (pause * 1000));
          } catch (InterruptedException ex) {
            stopped = true;
            break;
          }
        }
      }
    } finally {
      if (toGroups) {
        try {
          pk.getMethod("finish").invoke(null);
        } catch (Exception ex) {
          System.out.println("The group's avatars could not be saved: " + ex);
        }
      }
    }
    // (Pulsekit reads the run's outcome from its "Succeeded:" or "Failed:" line; Stop's avatars are kept too.)
    if (made > 0) System.out.println("Drawn from " + used.size() + " different texts of the " + texts.size());
    System.out.println((made == 0 ? "Failed: no avatar made" : "Succeeded: ") + (made == 0 ? "" : made + " avatar" + (made == 1 ? "" : "s") + " made" + (stopped ? " (stopped by Stop)" : ""))
        + (made == 0 || !toGroups ? "" : ", " + grouped + " into " + toProgram + "'s group " + toGroup + (same > 0 ? " (" + same + " there already)" : "")));
    if (has(a, "--to_avatar_db") && made > 0) System.out.println("Avatar db: " + made + " avatar" + (made == 1 ? "" : "s") + " for the Avatar editor's database" + (pk == null ? " (only in Pulsekit)" : " (the phone app adds them: the Avatar editor is there)"));
    if (has(a, "--auto_render") && made > 0) System.out.println("Auto render: " + made + " avatar" + (made == 1 ? "" : "s") + " rendered next, by " + arg(a, "--render_program", "SogniPadd"));
    return 0;
  }
}
