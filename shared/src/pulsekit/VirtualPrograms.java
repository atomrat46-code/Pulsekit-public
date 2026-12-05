package pulsekit;

import java.util.Arrays;
import java.util.List;

/**
 * Virtual programs: Autosend and Autosend2 (Secondary autosend) are programs of their own for the prompt tools,
 * though they run another program: their sections and groups (★, G, SC, Browse sections, Save), their recent
 * prompts and Program Section Collections are kept under their names. A section keeps the prompt, the program
 * sent to and the extra reference ("Prompt:", "program:", "extra_ref:", "swap:").
 */
public final class VirtualPrograms {
  private VirtualPrograms() {}

  public static final String AUTOSEND = "Autosend", AUTOSEND2 = "Autosend2";
  public static final List<String> ALL = Arrays.asList(AUTOSEND, AUTOSEND2);
  /** A section's rows besides the prompt. */
  public static final String PROGRAM = "--program", EXTRA_REF = "--extra_ref", SWAP = "--swap";

  /** The virtual program an Autosend setting (its key) belongs to: the second autosend's is Autosend2, the others Autosend. */
  public static String of(String programKey) {
    return programKey != null && programKey.contains("autosend2") ? AUTOSEND2 : AUTOSEND;
  }

  public static boolean is(String app) {
    return app != null && ALL.contains(SogniSections.app(app));
  }

  /** What Program Section Collections calls it. */
  public static String label(String app) {
    return is(app) ? app + " (virtual program)" : app;
  }

  /** Its section rows: Prompt, the program, the extra reference, swap order. */
  public static List<ProgramParams.Param> rows() {
    return Arrays.asList(row("--prompt", "Prompt"), row(PROGRAM, "Program"), row(EXTRA_REF, "Extra reference"), row(SWAP, "Swap order"));
  }

  static ProgramParams.Param row(String token, String label) {
    ProgramParams.Param p = new ProgramParams.Param();
    p.token = token;
    p.flag = true;
    p.takesValue = true;
    p.optional = true;
    p.label = label;
    return p;
  }
}
