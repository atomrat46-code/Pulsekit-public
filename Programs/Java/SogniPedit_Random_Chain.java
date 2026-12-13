/**
 * SogniPedit_Random_Chain: a chain step (Utils > Chaining), not a program to run on its own. SogniPedit is run on each
 * picture the step before made (a picture and its "_alt" twin: one outfit), its prompt a random outfit: clothes,
 * jewellery, a bag and something held, from a program's group names (SogniPadd's by default), often with random colours.
 * The pictures it makes go on to the next step. SogniPedit's own Params (model, LoRAs, size) are used for the rest.
 *
 * Usage: java SogniPedit_Random_Chain [--prompt <text>] [--outfit_groups SogniPadd] [--no_colors]
 *
 *   --prompt <text>        what the prompt starts with, before the outfit (empty: the step's Configure prompt, else
 *                          "Keep her face, hair, body and pose exactly the same; change only her outfit.").
 *   --outfit_groups P      the program whose group names the outfits are made of (default SogniPadd).
 *   --no_colors            no random colours added to the outfit's pieces.
 */
public final class SogniPedit_Random_Chain {
  private SogniPedit_Random_Chain() {}

  static final String USAGE = "Usage: java SogniPedit_Random_Chain [--prompt <text>] [--outfit_groups SogniPadd] [--no_colors]";

  public static void main(String[] args) {
    System.out.println(USAGE);
    System.out.println("Failed: SogniPedit_Random_Chain runs only as a chain step (Utils > Chaining: add it to a chain after a picture program)");
    if (System.getProperty("pulsekit.work") == null) System.exit(2);
  }
}
