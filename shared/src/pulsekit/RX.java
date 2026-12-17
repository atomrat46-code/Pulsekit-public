package pulsekit;

import java.util.regex.Pattern;

/**
 * Patterns made once and kept: String.replaceAll, replaceFirst and matches compile their pattern on every call (Android keeps
 * none), and sorting a folder's answers ran thousands of them a second (the CPU held for half a minute while saving).
 */
final class RX {
  private RX() {}

  private static final java.util.concurrent.ConcurrentHashMap<String, Pattern> MADE = new java.util.concurrent.ConcurrentHashMap<String, Pattern>();

  static Pattern p(String regex) {
    Pattern p = MADE.get(regex);
    if (p == null) {
      p = Pattern.compile(regex);
      MADE.put(regex, p);
    }
    return p;
  }

  static String all(String s, String regex, String with) {
    return p(regex).matcher(s).replaceAll(with);
  }

  static String first(String s, String regex, String with) {
    return p(regex).matcher(s).replaceFirst(with);
  }

  static boolean matches(String s, String regex) {
    return p(regex).matcher(s).matches();
  }
}
