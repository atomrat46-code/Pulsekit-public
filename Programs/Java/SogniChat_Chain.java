/**
 * SogniChat_Chain: a chain step (Utils > Chaining), not a program to run on its own. SogniChat is asked about each
 * picture the step before made (a picture and its "_alt" twin in one question); the answer, cleaned with the Auto-exclude
 * list, is the next step's prompt for the same picture(s), and with Write to groups it also goes into a program's groups
 * of the word list's words. Kept short and quick: only these settings, SogniChat's own Params left as they are.
 *
 * Usage: java SogniChat_Chain [--prompt <text>] [--model <model>] [--exclude_words] [--to_groups] [--word_list <name>] [--to_program SogniPadd]
 *
 *   --prompt <text>      the question asked about each picture (empty: the step's Configure prompt, else SogniChat's).
 *   --model <model>      the chat model (empty: SogniChat's).
 *   --exclude_words      each answer cleaned with the Auto-exclude list (Utils > Auto-exclude list) before it goes on.
 *   --to_groups          each answer also into the groups of --to_program named after the word list's words it has.
 *   --word_list <name>   the word list (Utils > Word lists) for --to_groups.
 *   --to_program P       the program whose groups get the answers (default SogniPadd).
 */
public final class SogniChat_Chain {
  private SogniChat_Chain() {}

  static final String USAGE = "Usage: java SogniChat_Chain [--prompt <text>] [--model <model>] [--exclude_words] [--to_groups] [--word_list <name>] [--to_program SogniPadd]";

  public static void main(String[] args) {
    System.out.println(USAGE);
    System.out.println("Failed: SogniChat_Chain runs only as a chain step (Utils > Chaining: add it to a chain after a picture program)");
    if (System.getProperty("pulsekit.work") == null) System.exit(2);
  }
}
