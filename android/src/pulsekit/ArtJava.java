package pulsekit;

import android.content.Context;
import dalvik.system.DexClassLoader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Compiles Java on the phone and runs it on ART.
 * ECJ and dx ship as assets. ART is the system runtime, loaded through DexClassLoader.
 */
public final class ArtJava {
  private static DexClassLoader ecjLoader;
  private static DexClassLoader dxLoader;
  private static File rtJar;
  /** assets/javax-midi.jar: javax.sound.midi for programs, which Android and rt.jar lack. */
  private static File midiJar;
  private static File resDir;

  private ArtJava() {}

  /** How long the calling thread's program may run (JavaRun.runMs). */
  private static final ThreadLocal<Long> LIMIT_MS = new ThreadLocal<Long>();
  /** Where the program thread (and the threads it starts) prints: its own run's log. */
  private static final InheritableThreadLocal<PrintStream> SINK = new InheritableThreadLocal<PrintStream>();
  private static PrintStream plainOut;
  private static PrintStream plainErr;

  /**
   * System.out and System.err, once, become streams that write to the printing thread's run (and
   * to its live log, for the "Running…" line), else where they wrote before: two programs running
   * at once (a Sogni video and a SogniChat) each keep their own output.
   */
  private static synchronized void route() {
    if (plainOut != null) return;
    plainOut = System.out;
    plainErr = System.err;
    try {
      System.setOut(new PrintStream(new Router(false), true, "UTF-8"));
      System.setErr(new PrintStream(new Router(true), true, "UTF-8"));
    } catch (java.io.UnsupportedEncodingException ex) {
      plainOut = null;
    }
  }

  private static final class Router extends java.io.OutputStream {
    private final boolean err;

    Router(boolean err) {
      this.err = err;
    }

    @Override
    public void write(int b) {
      this.write(new byte[] {(byte) b}, 0, 1);
    }

    @Override
    public void write(byte[] b, int off, int len) {
      PrintStream to = SINK.get();
      if (to == null) {
        PrintStream plain = this.err ? plainErr : plainOut;
        if (plain != null) plain.write(b, off, len);
        return;
      }
      to.write(b, off, len);
      JavaRun.Live live = JavaRun.live();
      if (live != null) {
        try {
          live.add(new String(b, off, len, "UTF-8"));
        } catch (java.io.UnsupportedEncodingException ignored) {
          // the log still has it
        }
      }
    }

    @Override
    public void flush() {
      PrintStream to = SINK.get();
      if (to != null) to.flush();
    }
  }

  public static JavaRun.Result run(String name, String source, byte[] bytes, List<String> argv) {
    LIMIT_MS.set(Long.valueOf(JavaRun.runMs(name, source, bytes)));
    String n = name == null || name.trim().isEmpty() ? "Main.java" : name.replaceAll("[\\\\/]", "_");
    String low = n.toLowerCase();
    File work = null;
    try {
      Context ctx = context();
      ensure(ctx);
      work = new File(ctx.getCacheDir(), "pyjav-" + System.nanoTime());
      if (!work.mkdirs()) return fail("Could not create a work folder");
      pinPath(work);
      File clsDir = new File(work, "cls");
      if (!clsDir.mkdirs()) return fail("Could not create a class folder");
      String main;
      String logHead;
      if (low.endsWith(".java")) {
        String src = source == null ? "" : source;
        if (src.trim().isEmpty()) return fail("That Java file is empty.");
        String fromName = n.substring(0, n.length() - 5);
        String declared = publicClassName(src);
        String simple = declared != null ? declared : fromName;
        File srcFile = new File(work, simple + ".java");
        write(srcFile, src.getBytes("UTF-8"));
        main = qualified(simple, src);
        logHead = "$ art " + main;
        // Compiled before with this same source: its program reused (each run of a batch compiled it again, the compiler a big
        // part of memory each time; with a big section database in memory too, a run's compiling ran out of memory).
        File cached = dexCache(ctx, n, src);
        if (cached != null && cached.isFile() && cached.length() > 0) {
          java.nio.file.Files.copy(cached.toPath(), new File(work, "pgm.dex").toPath());
          cached.setLastModified(System.currentTimeMillis());
          return invoke(ctx, work, new File(work, "pgm.dex"), main, argv, logHead, n);
        }
        String compiled = compile(srcFile, clsDir);
        if (compiled != null) return new JavaRun.Result(compiled, empty(), 1);
      } else if (low.endsWith(".jar")) {
        if (bytes == null || bytes.length == 0) return fail("No bytes for " + n);
        main = JavaRun.mainClass(bytes);
        if (main == null || main.isEmpty()) {
          return fail("No Main-Class in " + n + ".\nAdd Main-Class to META-INF/MANIFEST.MF.");
        }
        File jar = new File(work, n);
        write(jar, bytes);
        File program = prepareJar(ctx, jar);
        String dexed = dexInto(new File(work, "pgm.dex"), program);
        if (dexed != null) return new JavaRun.Result(dexed, empty(), 1);
        return invoke(ctx, work, new File(work, "pgm.dex"), main, argv, "$ art -jar " + n, n);
      } else if (low.endsWith(".class")) {
        if (bytes == null || bytes.length == 0) return fail("No bytes for " + n);
        main = thisClass(bytes);
        File cf = new File(clsDir, main.replace('.', '/') + ".class");
        File parent = cf.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) return fail("Could not place " + main);
        write(cf, bytes);
        logHead = "$ art " + main;
      } else {
        return fail("Pick a .py, .java, .class, or .jar file.");
      }
      if (!low.endsWith(".jar")) {
        // Android has no javax.sound.midi: a program that writes MIDI with it (MidiDrumGen) gets
        // the bundled stand-in, as a jar does in prepareJar.
        if (mentions(clsDir, "javax/sound/midi".getBytes("UTF-8"))) addMidiStandIn(ctx, clsDir);
        String dexed = dexInto(new File(work, "pgm.dex"), clsDir);
        if (dexed != null) return new JavaRun.Result(dexed, empty(), 1);
        if (low.endsWith(".java")) keepDex(ctx, n, source, new File(work, "pgm.dex"));
        return invoke(ctx, work, new File(work, "pgm.dex"), main, argv, logHead, n);
      }
      return fail("Could not run " + n);
    } catch (Throwable ex) {
      String m = ex.getMessage();
      return fail(m == null || m.isEmpty() ? ex.toString() : m);
    } finally {
      delete(work);
    }
  }

  /** A program's compiled form kept by its name and source (and this Pulsekit's version): the file, there or not. */
  static File dexCache(Context ctx, String name, String src) {
    try {
      java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
      long version = 0;
      try {
        version = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).lastUpdateTime;
      } catch (Throwable ignored) {
        // none: by the source alone
      }
      md.update((name + "\u0000" + version + "\u0000").getBytes("UTF-8"));
      md.update((src == null ? "" : src).getBytes("UTF-8"));
      StringBuilder h = new StringBuilder();
      for (byte b : md.digest()) h.append(String.format(java.util.Locale.ROOT, "%02x", b));
      return new File(ctx.getDir("dexcache", 0), h + ".dex");
    } catch (Throwable ex) {
      return null;
    }
  }

  /** The run's compiled program kept (the 40 newest kept). */
  static void keepDex(Context ctx, String name, String src, File dex) {
    try {
      File to = dexCache(ctx, name, src);
      if (to == null || !dex.isFile()) return;
      File tmp = new File(to.getPath() + ".tmp");
      java.nio.file.Files.copy(dex.toPath(), tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      if (!tmp.renameTo(to)) tmp.delete();
      File[] all = to.getParentFile().listFiles();
      if (all != null && all.length > 40) {
        java.util.Arrays.sort(all, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (int i = 40; i < all.length; i++) all[i].delete();
      }
    } catch (Throwable ignored) {
      // compiled again next time
    }
  }

  private static JavaRun.Result invoke(Context ctx, File work, File dex, String main, List<String> argv, String head, String skip) throws Exception {
    File opt = ctx.getDir("artopt", 0);
    DexClassLoader loader = new DexClassLoader(dex.getAbsolutePath(), opt.getAbsolutePath(), null, ArtJava.class.getClassLoader());
    Class<?> cls;
    try {
      cls = loader.loadClass(main);
    } catch (ClassNotFoundException ex) {
      return fail(head + "\nCould not find class " + main);
    }
    Method method;
    try {
      method = cls.getMethod("main", String[].class);
    } catch (NoSuchMethodException ex) {
      return fail(head + "\n" + main + " has no public static void main(String[]).");
    }
    final String[] args = zipsHere(main, work, placeInputs(work, argv));
    // DrumMidi_CRT --zip: its zips (written into the work folder's pk-zips) go into Download (or Download/<--zip_outdir>).
    final File zipsIn = new File(work, ZIPS);
    // SogniMusic --outdir: the run's files kept in Download/<that folder> (% codes filled in).
    String sub = runSub(main.replaceAll(".*\\.", "") + ".java", argv);
    lastSub = sub;
    if (sub != null && !sub.startsWith("content:")) System.setProperty("pulsekit.outdir", new File(downloads(), sub).getAbsolutePath());
    final int[] code = new int[] {0};
    final StringBuilder err = new StringBuilder();
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    final PrintStream ps = new PrintStream(bos, true, "UTF-8");
    route();
    String oldDir = System.getProperty("user.dir");
    String shown = head;
    for (int i = 0; i < args.length; i++) shown = shown + " " + args[i];
    final String logHead = shown;
    java.util.HashSet<String> before = new java.util.HashSet<String>();
    // The argument files outside the work folder as they were: only one the run writes (an output given
    // as a path) is saved after it, not an input (a picture, a prompt file) it only read.
    final java.util.Map<String, Long> argWas = new java.util.HashMap<String, Long>();
    for (int i = 0; args != null && i < args.length; i++) {
      File a = new File(args[i]);
      argWas.put(args[i], Long.valueOf(a.isFile() ? a.lastModified() * 31 + a.length() : -1L));
    }
    File[] prior = work.listFiles();
    if (prior != null) {
      for (int i = 0; i < prior.length; i++) {
        if (prior[i].isFile()) before.add(prior[i].getName());
      }
    }
    Thread t = new Thread(new Runnable() {
      @Override
      public void run() {
        try {
          SINK.set(ps);
          method.invoke(null, (Object) args);
        } catch (Throwable ex) {
          Throwable c = ex.getCause() == null ? ex : ex.getCause();
          code[0] = 1;
          c.printStackTrace(ps);
          err.append(c.getMessage() == null ? c.toString() : c.getMessage());
        }
      }
    }, "pulsekit-art-main");
    t.setContextClassLoader(loader);
    exemptHidden();
    pinPath(work);
    String oldCwd = cwd();
    boolean moved = chdir(work.getAbsolutePath());
    try {
      System.setProperty("user.dir", work.getAbsolutePath());
      t.start();
      long limit = LIMIT_MS.get() == null ? JavaRun.RUN_MS : LIMIT_MS.get().longValue();
      long end = System.currentTimeMillis() + limit;
      JavaRun.Live live = JavaRun.live();
      // A folder of files (SogniChat's input folder): kept going while it prints, the limit from its last output.
      final boolean many = JavaRun.manyFiles(java.util.Arrays.asList(args));
      // Waited in steps, so Abort (DrumMidi found no hits) stops the run at once.
      while (t.isAlive() && System.currentTimeMillis() < (end = JavaRun.endFor(end, limit, live, many)) && !(live != null && live.aborted()))
        t.join(Math.min(500L, Math.max(1L, end - System.currentTimeMillis())));
      if (t.isAlive()) {
        t.interrupt();
        boolean stopped = live != null && live.aborted();
        code[0] = stopped ? 130 : 124;
        ps.println(stopped ? "Aborted." : many ? "Timed out (no output for " + (limit / 1000) + "s)." : "Timed out (" + (limit / 1000) + "s).");
      }
      ps.flush();
    } finally {
      if (oldDir != null) System.setProperty("user.dir", oldDir);
      if (moved) chdir(oldCwd == null ? "/" : oldCwd);
    }
    List<JavaRun.FileOut> files = new ArrayList<JavaRun.FileOut>();
    File[] kids = work.listFiles();
    if (kids != null) {
      // Many files (a SogniMusic run of 96 tracks): saving them takes a while after the program's last line, so
      // the Running line says so as it goes.
      JavaRun.Live live = JavaRun.live();
      int toSave = 0, savedCount = 0;
      for (File f : kids) if (f.isFile() && !before.contains(f.getName()) && !f.getName().endsWith(".class") && !f.getName().endsWith(".dex")) toSave++;
      if (live != null && toSave > 5) live.add("Saving " + toSave + " files into Download, please wait\u2026\n");
      for (File f : kids) {
        if (!f.isFile()) continue;
        String fn = f.getName();
        if (before.contains(fn)) continue;
        if (fn.equals(skip) || fn.endsWith(".class") || fn.endsWith(".dex") || fn.endsWith(".java")) continue;
        if (f.length() > JavaRun.maxFileBytes(fn)) continue;
        savedCount++;
        if (live != null && toSave > 5 && savedCount % 10 == 0) live.add("Saved " + savedCount + " of " + toSave + " files\u2026\n");
        byte[] body = read(f);
        JavaRun.FileOut out = new JavaRun.FileOut(fn, body);
        files.add(out);
        // A prompt sheet (--saveprompt) is written to disk after the run, once PyJav knows where it
        // goes (and not at all when it is the same as one in the library already: PromptSave).
        if (PromptSave.isSheetFile(out)) continue;
        // SogniChat's raw answer when its processed copy is saved (an Output folder given): read, not written.
        if (fn.toLowerCase(java.util.Locale.ROOT).endsWith(".txt") && rawTextOff) continue;
        String saved = publish(ctx, fn, body, sub);
        if (saved != null) ps.println("saved " + saved);
        if (fellBack != null) {
          ps.println(fellBack);
          fellBack = null;
        }
      }
    }
    File[] zips = zipsIn.listFiles();
    if (zips != null) {
      for (File z : zips) {
        if (!z.isFile() || !z.getName().endsWith(".zip")) continue;
        byte[] body = read(z);
        files.add(new JavaRun.FileOut(z.getName(), body));
        String saved = publish(ctx, z.getName(), body, zipSub);
        if (saved != null) ps.println("saved " + saved);
        z.delete();
      }
      zipsIn.delete();
    }
    if (args != null) {
      for (int i = 0; i < args.length; i++) {
        File extra = new File(args[i]);
        if (!extra.isFile()) continue;
        File parent = extra.getParentFile();
        if (parent != null && work.equals(parent)) continue;
        boolean seen = false;
        for (int j = 0; j < files.size(); j++) {
          if (extra.getName().equals(files.get(j).name)) seen = true;
        }
        if (seen || extra.length() > 3000000L) continue;
        Long was = argWas.get(args[i]);
        if (was != null && was.longValue() == extra.lastModified() * 31 + extra.length()) continue;
        byte[] body = read(extra);
        files.add(new JavaRun.FileOut(extra.getName(), body));
        String saved = publish(ctx, extra.getName(), body, sub);
        if (saved != null) ps.println("saved " + saved);
      }
    }
    addLoggedMidi(bos.toString("UTF-8"), files, ctx);
    String log = logHead + "\nART · compiled on this phone\n" + bos.toString("UTF-8");
    if (err.length() > 0 && bos.size() == 0) log = log + err;
    return new JavaRun.Result(log, files, code[0]);
  }

  private static void addLoggedMidi(String log, List<JavaRun.FileOut> files, Context ctx) {
    if (log == null || files == null) return;
    int at = 0;
    String mark = "MIDI Extracted to:";
    while (at >= 0) {
      at = log.indexOf(mark, at);
      if (at < 0) break;
      int start = at + mark.length();
      int end = log.indexOf('\n', start);
      String path = (end < 0 ? log.substring(start) : log.substring(start, end)).trim();
      at = end < 0 ? -1 : end + 1;
      if (path.length() == 0) continue;
      File extra = new File(path);
      if (!extra.isFile() || extra.length() > 3000000L) continue;
      boolean seen = false;
      for (int j = 0; j < files.size(); j++) {
        if (extra.getName().equals(files.get(j).name)) seen = true;
      }
      if (seen) continue;
      try {
        byte[] body = read(extra);
        files.add(new JavaRun.FileOut(extra.getName(), body));
        publish(ctx, extra.getName(), body);
      } catch (Exception ignored) {}
    }
  }

  private static String publicClassName(String src) {
    if (src == null) return null;
    java.util.regex.Matcher m = java.util.regex.Pattern
        .compile("(?m)^\\s*public\\s+(?:final\\s+|abstract\\s+)?class\\s+(\\w+)")
        .matcher(src);
    return m.find() ? m.group(1) : null;
  }

  private static String qualified(String simple, String src) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^\\s*package\\s+([\\w.]+)\\s*;").matcher(src == null ? "" : src);
    if (m.find()) return m.group(1) + "." + simple;
    return simple;
  }

  private static String compile(File source, File dest) throws Exception {
    Class<?> em = Class.forName("org.eclipse.jdt.internal.compiler.batch.Main", true, ecjLoader);
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter(sw, true);
    Object compiler = em.getConstructor(PrintWriter.class, PrintWriter.class, boolean.class, java.util.Map.class)
        .newInstance(pw, pw, Boolean.FALSE, null);
    em.getField("systemExitWhenFinished").setBoolean(compiler, false);
    String rt = rtJar.getAbsolutePath();
    // javax.sound.midi (MidiDrumGen) compiles against the bundled stand-in; addMidiStandIn ships it.
    String cp = midiJar != null ? rt + File.pathSeparator + midiJar.getAbsolutePath() : rt;
    boolean ok = ((Boolean) em.getMethod("compile", String[].class).invoke(compiler, (Object) new String[] {
        "-bootclasspath", rt,
        "-classpath", cp,
        "-1.8",
        "-encoding", "UTF-8",
        "-proc:none",
        "-d", dest.getAbsolutePath(),
        source.getAbsolutePath()
    })).booleanValue();
    if (ok) return null;
    String msg = sw.toString().trim();
    if (msg.isEmpty()) msg = "Java compile failed.";
    return "$ art javac " + source.getName() + "\n" + msg
        + "\nThe in-app compiler sees java.* and javax.* (not Android SDK classes).";
  }

  /** Android resolves a relative File against "/", which is read-only (EROFS). */
  private static String cwd() {
    try {
      Object v = Class.forName("android.system.Os").getMethod("getcwd").invoke(null);
      return v == null ? null : String.valueOf(v);
    } catch (Throwable ex) {
      return null;
    }
  }

  private static boolean chdir(String path) {
    try {
      Class.forName("android.system.Os").getMethod("chdir", String.class).invoke(null, path);
      return true;
    } catch (Throwable ex) {
      return false;
    }
  }

  /** Keep relative files off "/". Called from startup and again before a program runs. */
  public static void pinWorkDir(Context ctx) {
    if (ctx == null) return;
    File dir = ctx.getFilesDir();
    if (dir != null) pinPath(dir);
  }

  private static void pinPath(File dir) {
    if (dir == null) return;
    String path = dir.getAbsolutePath();
    System.setProperty("pulsekit.work", path);
    System.setProperty("user.dir", path);
    System.setProperty("java.io.tmpdir", path);
    chdir(path);
  }

  /** Android 9+ hides Os.chdir. Ask the runtime to allow it before changing folder. */
  private static void exemptHidden() {
    try {
      Method getDeclaredMethod = Class.class.getDeclaredMethod("getDeclaredMethod", String.class, Class[].class);
      Method forName = Class.class.getDeclaredMethod("forName", String.class);
      Class<?> vm = (Class<?>) forName.invoke(null, "dalvik.system.VMRuntime");
      Method getRuntime = (Method) getDeclaredMethod.invoke(vm, "getRuntime", null);
      Method setEx = (Method) getDeclaredMethod.invoke(vm, "setHiddenApiExemptions", new Class[] {String[].class});
      Object runtime = getRuntime.invoke(null);
      setEx.invoke(runtime, (Object) new String[] {"L"});
    } catch (Throwable ignored) {}
  }

  /**
   * Replace an old MIDI writer that opens a relative path. That path lands on "/"
   * and Android returns EROFS. A failed rewrite is reported instead of ignored.
   */
  private static File prepareJar(Context ctx, File jar) throws Exception {
    byte[] fixed = assetBytes(ctx, "MidiSystem.class");
    boolean javaxRef = jarMentions(jar, "javax/sound/midi");
    java.util.Map<String, byte[]> extra = new java.util.HashMap<String, byte[]>();
    if (javaxRef) {
      ZipFile lib = new ZipFile(assetFile(ctx, "javax-midi.jar"));
      try {
        java.util.Enumeration<? extends ZipEntry> entries = lib.entries();
        while (entries.hasMoreElements()) {
          ZipEntry entry = entries.nextElement();
          if (entry.isDirectory()) continue;
          extra.put(entry.getName(), readStream(lib.getInputStream(entry)));
        }
      } finally {
        lib.close();
      }
    }
    File out = new File(jar.getParentFile(), "run.jar");
    boolean replaced = false;
    boolean hadMidi = false;
    ZipFile inZip = new ZipFile(jar);
    try {
      java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(new FileOutputStream(out));
      try {
        java.util.Enumeration<? extends ZipEntry> entries = inZip.entries();
        byte[] buf = new byte[8192];
        while (entries.hasMoreElements()) {
          ZipEntry entry = entries.nextElement();
          String name = entry.getName();
          if (extra.containsKey(name)) continue;
          if ("midi/MidiSystem.class".equals(name)) hadMidi = true;
          zos.putNextEntry(new ZipEntry(name));
          if ("midi/MidiSystem.class".equals(name)) {
            zos.write(fixed);
            replaced = true;
          } else if (!entry.isDirectory()) {
            InputStream in = inZip.getInputStream(entry);
            int n;
            while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
            in.close();
          }
          zos.closeEntry();
        }
        for (java.util.Map.Entry<String, byte[]> e : extra.entrySet()) {
          zos.putNextEntry(new ZipEntry(e.getKey()));
          zos.write(e.getValue());
          zos.closeEntry();
        }
      } finally {
        zos.close();
      }
    } finally {
      inZip.close();
    }
    if (hadMidi && !replaced) throw new Exception("Could not replace the MIDI writer");
    if (hadMidi) {
      ZipFile check = new ZipFile(out);
      try {
        ZipEntry got = check.getEntry("midi/MidiSystem.class");
        if (got == null) throw new Exception("MIDI writer missing after rewrite");
        if (!same(readStream(check.getInputStream(got)), fixed)) throw new Exception("MIDI writer was not updated");
      } finally {
        check.close();
      }
    }
    return out;
  }

  /** True when a .class file under `dir` holds these bytes. */
  private static boolean mentions(File dir, byte[] want) throws Exception {
    File[] kids = dir.listFiles();
    if (kids == null) return false;
    for (File f : kids) {
      if (f.isDirectory() && mentions(f, want)) return true;
      if (f.isFile() && f.getName().endsWith(".class") && indexOf(read(f), want) >= 0) return true;
    }
    return false;
  }

  /** Puts the bundled javax.sound.midi classes (assets/javax-midi.jar) beside a program's own classes. */
  private static void addMidiStandIn(Context ctx, File clsDir) throws Exception {
    ZipFile lib = new ZipFile(assetFile(ctx, "javax-midi.jar"));
    try {
      java.util.Enumeration<? extends ZipEntry> entries = lib.entries();
      while (entries.hasMoreElements()) {
        ZipEntry entry = entries.nextElement();
        if (entry.isDirectory() || !entry.getName().endsWith(".class")) continue;
        write(new File(clsDir, entry.getName()), readStream(lib.getInputStream(entry)));
      }
    } finally {
      lib.close();
    }
  }

  private static boolean jarMentions(File jar, String needle) throws Exception {
    byte[] want = needle.getBytes("UTF-8");
    ZipFile zip = new ZipFile(jar);
    try {
      java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
      while (entries.hasMoreElements()) {
        ZipEntry entry = entries.nextElement();
        if (entry.isDirectory()) continue;
        String name = entry.getName();
        if (name.indexOf(needle) >= 0) return true;
        if (!name.endsWith(".class")) continue;
        if (indexOf(readStream(zip.getInputStream(entry)), want) >= 0) return true;
      }
    } finally {
      zip.close();
    }
    return false;
  }

  private static boolean same(byte[] a, byte[] b) {
    if (a == null || b == null || a.length != b.length) return false;
    for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
    return true;
  }

  private static int indexOf(byte[] data, byte[] needle) {
    if (data == null || needle == null || needle.length == 0 || data.length < needle.length) return -1;
    outer:
    for (int i = 0; i <= data.length - needle.length; i++) {
      for (int j = 0; j < needle.length; j++) if (data[i + j] != needle[j]) continue outer;
      return i;
    }
    return -1;
  }

  private static byte[] assetBytes(Context ctx, String name) throws Exception {
    return readAsset(ctx, name);
  }

  private static File assetFile(Context ctx, String name) throws Exception {
    File out = new File(ctx.getCacheDir(), "asset-" + name.replace('/', '_'));
    write(out, readAsset(ctx, name));
    return out;
  }

  /** Copy a browsed input into the work folder and pass that path to main. */
  private static String[] placeInputs(File work, List<String> argv) throws Exception {
    if (argv == null || argv.isEmpty()) return new String[0];
    String[] args = argv.toArray(new String[argv.size()]);
    for (int i = 0; i < args.length; i++) {
      if (args[i] == null || args[i].length() == 0) continue;
      File src = new File(args[i]);
      if (!src.isFile()) {
        String lowArg = args[i].toLowerCase();
        if (lowArg.endsWith(".mid") || lowArg.endsWith(".midi")) {
          String base = src.getName();
          if (base == null || base.length() == 0) base = "output.mid";
          args[i] = new File(work, base).getAbsolutePath();
        }
        continue;
      }
      File dest = new File(work, src.getName());
      if (!src.getAbsolutePath().equals(dest.getAbsolutePath())) {
        streamCopy(src, dest);
      }
      args[i] = dest.getAbsolutePath();
    }
    return args;
  }

  private static void streamCopy(File src, File dest) throws Exception {
    File parent = dest.getParentFile();
    if (parent != null && !parent.isDirectory()) parent.mkdirs();
    FileInputStream in = new FileInputStream(src);
    try {
      FileOutputStream out = new FileOutputStream(dest);
      try {
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
      } finally {
        out.close();
      }
    } finally {
      in.close();
    }
  }

  private static byte[] readAsset(Context ctx, String name) throws Exception {
    ZipFile apk = new ZipFile(ctx.getApplicationInfo().sourceDir);
    try {
      ZipEntry entry = apk.getEntry("assets/" + name);
      if (entry == null) throw new Exception("Missing asset " + name);
      return readStream(apk.getInputStream(entry));
    } finally {
      apk.close();
    }
  }

  private static byte[] readStream(InputStream in) throws Exception {
    try {
      ByteArrayOutputStream bos = new ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      int n;
      while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
      return bos.toByteArray();
    } finally {
      in.close();
    }
  }

  private static String dexInto(File outDex, File input) throws Exception {
    Class<?> dxMain = Class.forName("com.android.dx.command.dexer.Main", true, dxLoader);
    Class<?> argsCls = Class.forName("com.android.dx.command.dexer.Main$Arguments", true, dxLoader);
    Object arguments = argsCls.getConstructor().newInstance();
    Method parse = argsCls.getDeclaredMethod("parse", String[].class);
    parse.setAccessible(true);
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    PrintStream old = System.err;
    PrintStream ps = new PrintStream(err, true, "UTF-8");
    int code;
    try {
      System.setErr(ps);
      parse.invoke(arguments, (Object) new String[] {
          "--core-library",
          "--min-sdk-version=24",
          "--output=" + outDex.getAbsolutePath(),
          input.getAbsolutePath()
      });
      code = ((Integer) dxMain.getMethod("run", argsCls).invoke(null, arguments)).intValue();
      try {
        dxMain.getMethod("clearInternTables").invoke(null);
      } catch (Throwable ignored) {}
    } finally {
      System.setErr(old);
    }
    if (code == 0 && outDex.isFile()) return null;
    String msg = err.toString("UTF-8").trim();
    if (msg.isEmpty()) msg = "Could not convert that program to DEX (code " + code + ").";
    return msg;
  }

  private static void ensure(Context ctx) throws Exception {
    if (ecjLoader != null && dxLoader != null && rtJar != null && rtJar.isFile() && midiJar != null && midiJar.isFile()) return;
    File dir = ctx.getDir("art", 0);
    rtJar = extract(ctx, dir, "rt.jar");
    midiJar = extract(ctx, dir, "javax-midi.jar");
    File ecjDex = extract(ctx, dir, "ecj.dex");
    File dxDex = extract(ctx, dir, "dx.dex");
    File resZip = extract(ctx, dir, "ecj-res.zip");
    resDir = new File(dir, "res");
    if (!new File(resDir, "org/eclipse/jdt/internal/compiler/batch/messages.properties").isFile()) {
      unzip(resZip, resDir);
    }
    File opt = ctx.getDir("artopt", 0);
    ClassLoader parent = ArtJava.class.getClassLoader();
    ecjLoader = new ResDexLoader(ecjDex.getAbsolutePath(), opt.getAbsolutePath(), parent, resDir);
    dxLoader = new DexClassLoader(dxDex.getAbsolutePath(), opt.getAbsolutePath(), null, parent);
  }

  private static File extract(Context ctx, File dir, String name) throws Exception {
    File out = new File(dir, name);
    if (out.isFile() && out.length() > 0) return out;
    ZipFile apk = new ZipFile(ctx.getApplicationInfo().sourceDir);
    try {
      ZipEntry e = apk.getEntry("assets/" + name);
      if (e == null) throw new Exception("Missing assets/" + name + " in the APK.");
      InputStream in = apk.getInputStream(e);
      try {
        writeStream(out, in);
      } finally {
        in.close();
      }
    } finally {
      apk.close();
    }
    return out;
  }

  private static void unzip(File zip, File dest) throws Exception {
    ZipFile z = new ZipFile(zip);
    try {
      java.util.Enumeration<? extends ZipEntry> en = z.entries();
      byte[] buf = new byte[8192];
      while (en.hasMoreElements()) {
        ZipEntry e = en.nextElement();
        if (e.isDirectory()) continue;
        String name = e.getName();
        if (name.contains("..")) continue;
        File f = new File(dest, name);
        File parent = f.getParentFile();
        if (parent != null && !parent.isDirectory()) parent.mkdirs();
        InputStream in = z.getInputStream(e);
        try {
          writeStream(f, in);
        } finally {
          in.close();
        }
      }
    } finally {
      z.close();
    }
  }

  /** Dex loader that also serves ECJ's properties from an unpacked resource tree. */
  public static final class ResDexLoader extends DexClassLoader {
    private final File res;

    ResDexLoader(String dex, String opt, ClassLoader parent, File res) {
      super(dex, opt, null, parent);
      this.res = res;
    }

    @Override
    public java.net.URL getResource(String name) {
      try {
        File f = new File(res, name);
        if (f.isFile()) return f.toURI().toURL();
      } catch (Exception ignored) {}
      return super.getResource(name);
    }

    @Override
    public InputStream getResourceAsStream(String name) {
      try {
        File f = new File(res, name);
        if (f.isFile()) return new java.io.FileInputStream(f);
      } catch (Exception ignored) {}
      return super.getResourceAsStream(name);
    }
  }

  static Context context() throws Exception {
    Class<?> at = Class.forName("android.app.ActivityThread");
    Object app = at.getMethod("currentApplication").invoke(null);
    if (!(app instanceof Context)) throw new Exception("Android runtime is not ready yet.");
    return (Context) app;
  }

  static String thisClass(byte[] b) throws Exception {
    if (b == null || b.length < 10 || (b[0] & 255) != 0xCA || (b[1] & 255) != 0xFE || (b[2] & 255) != 0xBA || (b[3] & 255) != 0xBE) {
      throw new Exception("That file is not a Java class.");
    }
    int count = u2(b, 8);
    String[] utf = new String[count];
    int[] klass = new int[count];
    int i = 10;
    for (int idx = 1; idx < count; idx++) {
      int tag = b[i++] & 255;
      if (tag == 1) {
        int len = u2(b, i);
        i += 2;
        utf[idx] = new String(b, i, len, "UTF-8");
        i += len;
      } else if (tag == 7 || tag == 8 || tag == 16 || tag == 19 || tag == 20) {
        if (tag == 7) klass[idx] = u2(b, i);
        i += 2;
      } else if (tag == 15) {
        i += 3;
      } else if (tag == 5 || tag == 6) {
        i += 8;
        idx++;
      } else if (tag == 3 || tag == 4 || tag == 9 || tag == 10 || tag == 11 || tag == 12 || tag == 17 || tag == 18) {
        i += 4;
      } else {
        throw new Exception("Unsupported class-file tag " + tag);
      }
    }
    int thisIndex = u2(b, i + 2);
    String internal = utf[klass[thisIndex]];
    if (internal == null) throw new Exception("Could not read the class name.");
    return internal.replace('/', '.');
  }

  private static int u2(byte[] b, int i) {
    return ((b[i] & 255) << 8) | (b[i + 1] & 255);
  }

  private static List<JavaRun.FileOut> empty() {
    return new ArrayList<JavaRun.FileOut>();
  }

  private static JavaRun.Result fail(String msg) {
    return new JavaRun.Result(msg, empty(), 1);
  }

  /**
   * Copy a program output file to the program files folder chosen in Drum Midi Settings, else to
   * Download. Android opens relative paths on "/", which is read-only.
   */
  /** The work folder's folder DrumMidi_CRT --zip writes its zips into (then kept in Download). */
  static final String ZIPS = "pk-zips";
  /** DrumMidi_CRT --zip_outdir of the run going on: its folder under Download (% codes filled in), or null for Download itself. */
  static volatile String zipSub;

  /**
   * DrumMidi_CRT --zip (one WAV, or --zip_outdir given as a relative folder): its zips written into the
   * work folder's pk-zips, to be kept in Download (Download/<that folder>); a whole path stays as it is.
   */
  static String[] zipsHere(String main, File work, String[] args) {
    zipSub = null;
    if (args == null || !ProgramFolder.isDrumMidi(main.replaceAll(".*\\.", "") + ".jar")) return args;
    List<String> a = new ArrayList<String>(java.util.Arrays.asList(args));
    boolean zip = a.contains("--zip") || a.contains("--zip_mb");
    int at = a.indexOf("--zip_outdir");
    String to = new File(work, ZIPS).getAbsolutePath();
    if (at >= 0 && at + 1 < a.size()) {
      String given = a.get(at + 1).trim();
      if (new File(given).isAbsolute()) return args;
      // A folder picked with Browse outside Download: the zips are written there (publish's content: sub).
      if (given.startsWith("content:")) {
        zipSub = given;
        a.set(at + 1, to);
        return a.toArray(new String[0]);
      }
      String sub = ProgramFolder.subdir(given, downloads()).replaceAll("(^|/)\\.\\.?(?=/|$)", "").replaceAll("/+", "/").replaceAll("^/|/$", "");
      zipSub = sub.length() == 0 ? null : sub;
      a.set(at + 1, to);
    } else if (zip && !a.contains("--dir")) {
      a.add("--zip_outdir");
      a.add(to);
    } else {
      return args;
    }
    return a.toArray(new String[0]);
  }

  /** SogniMusic --outdir of the run that went last: its folder under Download (% codes filled in), or null. */
  static volatile String lastSub;

  /** Between a picked folder's address and a folder inside it in a run's `sub` (subOf). */
  static final String TREE_SUB = "|";

  /** The folder `path` (a/b) is in the picked folder `tree` already. */
  static boolean treeHas(String tree, String path) {
    try {
      Context ctx = context();
      android.net.Uri treeUri = android.net.Uri.parse(tree);
      android.net.Uri dir = tree.contains("/document/") ? treeUri : android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, android.provider.DocumentsContract.getTreeDocumentId(treeUri));
      for (String part : path.split("/")) {
        if (part.isEmpty()) continue;
        dir = childDir(ctx, treeUri, dir, part);
        if (dir == null) return false;
      }
      return true;
    } catch (Throwable ex) {
      return false;
    }
  }

  /** The public Download folder. */
  static File downloads() {
    return android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
  }

  /** A run's --outdir under Download (SogniMusic's), its % codes filled in; else a batch's Batch folder; null when none. */
  static String runSub(String program, List<String> argv) {
    // A batch's Batch folder comes first: it overrides the program's own folder settings.
    if (batchSub != null) return batchSub;
    return subOf(ProgramFolder.outdirArg(program, argv));
  }

  /** SogniChat's run going on has Output name: its raw chat not written (PyJav sets it at each run's start). */
  static volatile boolean rawTextOff;

  /** Params' Batch folder of the batch run going on (PyJav sets it at each run's start), or null. */
  static volatile String batchSub;

  /** Why the last write into a picked folder failed (the run's log says it). */
  static volatile String treeError;
  /** A save meant for a picked folder that went into Download instead: what the run's log says (once). */
  static volatile String fellBack;

  /** A folder given in Params (--outdir, --zip_outdir) as Download's subfolder (% codes filled in), or a picked folder's address. */
  static String subOf(String pattern) {
    if (pattern == null) return null;
    // A folder picked with Browse outside Download: the folder itself (Android's address for it); a
    // folder written after it (content://.../tree/primary%3Amidi/%n, run%ddmmyy) its folder inside, %
    // codes filled in (%n: the first number whose folder is not there yet), kept as "<tree>|<folder>".
    if (pattern.startsWith("content:")) {
      int t = pattern.indexOf("/tree/");
      int end = t < 0 ? -1 : pattern.indexOf('/', t + "/tree/".length());
      if (end < 0) return pattern;
      String treeAt = pattern.substring(0, end);
      String rest = pattern.substring(end);
      // A folder picked inside an allowed one ("…/tree/primary%3A.bck/document/primary%3A.bck%2Fkv%2Fai%2FRandomizer"): that folder
      // itself, its document address ("document/…" was taken for folders to make: the texts went into .bck/document/primary%3A…).
      if (rest.startsWith("/document/")) {
        int e2 = rest.indexOf('/', "/document/".length());
        treeAt = e2 < 0 ? pattern : pattern.substring(0, end + e2);
        rest = e2 < 0 ? "" : rest.substring(e2);
      }
      final String tree = treeAt;
      String inside = rest.replaceAll("^/+|/+$", "");
      if (inside.isEmpty()) return tree;
      String filled = DownloadMove.expand(inside, java.util.Calendar.getInstance(), head -> treeHas(tree, head)).replaceAll("(^|/)\\.\\.?(?=/|$)", "")
          .replaceAll("/+", "/").replaceAll("^/|/$", "");
      return filled.isEmpty() ? tree : tree + TREE_SUB + filled;
    }
    String sub = ProgramFolder.subdir(pattern, downloads()).replaceAll("(^|/)\\.\\.?(?=/|$)", "").replaceAll("/+", "/").replaceAll("^/|/$", "");
    return sub.length() == 0 ? null : sub;
  }

  /**
   * As publish(), into Download/`sub` when it is given (with a program files folder chosen in Drum Midi
   * Settings: into `sub` in that folder); `sub` a picked folder's address: into that folder.
   */
  static String publish(Context ctx, String name, byte[] data, String sub) {
    // Nothing to write (a download that brought nothing): no empty file made.
    if (data == null || data.length == 0) return null;
    if (sub == null || sub.length() == 0) return publish(ctx, name, data);
    if (sub.startsWith("content:")) {
      // "<tree>|<folder>": into that folder in the picked one (made when missing).
      int bar = sub.indexOf(TREE_SUB);
      String tree = bar < 0 ? sub : sub.substring(0, bar), inside = bar < 0 ? null : sub.substring(bar + TREE_SUB.length());
      String picked = toTree(ctx, tree, ProgramFolder.labelOf(tree), inside, name.replace('\\', '_').replace('/', '_'), data);
      if (picked != null) return picked;
      // The folder could not be written (its permission lost): said in the run's log, saved into Download instead.
      String fallback = publish(ctx, name, data);
      fellBack = "Could not write into the folder " + ProgramFolder.labelOf(tree) + (treeError != null ? " (" + treeError + ")" : "") + ": saved into Download instead; pick the folder again with Browse";
      return fallback;
    }
    String chosen = ProgramFolder.get() != null ? toTree(ctx, ProgramFolder.get(), ProgramFolder.label(), sub, name.replace('\\', '_').replace('/', '_'), data) : null;
    if (chosen != null) return chosen;
    if (android.os.Build.VERSION.SDK_INT >= 29) {
      String safe = name.replace('\\', '_').replace('/', '_');
      for (String given : new String[] {safe, stamped(safe, ""), stamped(safe, "-" + (System.nanoTime() % 1000))}) {
        String saved = toDownloads(ctx, given, data, sub);
        if (saved != null) return saved;
      }
      return publish(ctx, name, data);
    }
    // Before Android 10: the folder itself.
    try {
      File dir = new File(downloads(), sub);
      dir.mkdirs();
      File out = new File(dir, name.replace('\\', '_').replace('/', '_'));
      write(out, data);
      return "Download/" + sub + "/" + out.getName();
    } catch (Throwable ex) {
      return publish(ctx, name, data);
    }
  }

  static String publish(Context ctx, String name, byte[] data) {
    if (ctx == null || name == null || data == null || data.length == 0) return null;
    String safe = name.replace('\\', '_').replace('/', '_');
    // A file manager with the same folder open can keep a write from going through for a moment:
    // tried again after a short wait before the file goes anywhere else.
    for (int attempt = 0; attempt < 3; attempt++) {
      if (attempt > 0) {
        // Never waited for on the screen's thread.
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) break;
        try {
          Thread.sleep(400L * attempt);
        } catch (InterruptedException ex) {
          Thread.currentThread().interrupt();
          break;
        }
      }
      String chosen = toFolder(ctx, safe, data);
      if (chosen != null) return chosen;
      if (android.os.Build.VERSION.SDK_INT >= 29) {
        // Download numbers a second copy "name (1).png", but only up to "name (32).png": after that it
        // takes no more of that name, so the file gets the time it was made in its name instead.
        for (String given : new String[] {safe, stamped(safe, ""), stamped(safe, "-" + (System.nanoTime() % 1000))}) {
          String saved = toDownloads(ctx, given, data);
          if (saved != null) return saved;
        }
      } else break;
    }
    try {
      File dir = ctx.getExternalFilesDir(null);
      if (dir == null) dir = ctx.getFilesDir();
      write(new File(dir, safe), data);
      return dir.getAbsolutePath() + "/" + safe;
    } catch (Throwable ignored) {
      return null;
    }
  }

  /**
   * Where each file publish() wrote went, by what it said ("Download/x.png" -> its content://
   * address): File > Downloads renames, moves and deletes it there.
   */
  static final java.util.Map<String, String> SAVED = new java.util.concurrent.ConcurrentHashMap<String, String>();

  /** Where a file of this name was saved last (its address, else what publish() said), or null. */
  static String savedAddress(String name) {
    if (name == null) return null;
    for (java.util.Map.Entry<String, String> e : SAVED.entrySet()) {
      String k = e.getKey();
      if (k.equals(name) || k.endsWith("/" + name)) return e.getValue() != null ? e.getValue() : k;
    }
    return null;
  }

  /** Writes the file into Download as `safe` (or Download's own "safe (n)"); null when Download takes no file of that name. */
  private static String toDownloads(Context ctx, String safe, byte[] data) {
    return toDownloads(ctx, safe, data, null);
  }

  /** As above, into Download/`sub` (null: Download itself). */
  private static String toDownloads(Context ctx, String safe, byte[] data, String sub) {
    String folder = sub == null || sub.length() == 0 ? "" : "/" + sub;
    android.net.Uri uri = null;
    try {
      android.content.ContentValues v = new android.content.ContentValues();
      v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, safe);
      v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mimeOf(safe));
      v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + folder);
      uri = ctx.getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
      if (uri == null) return null;
      java.io.OutputStream os = ctx.getContentResolver().openOutputStream(uri);
      if (os == null) return null;
      try {
        os.write(data);
      } finally {
        os.close();
      }
      SAVED.put("Download" + folder + "/" + safe, uri.toString());
      return "Download" + folder + "/" + safe;
    } catch (Throwable ex) {
      if (uri != null) {
        try {
          ctx.getContentResolver().delete(uri, null, null);
        } catch (Throwable ignored) {}
      }
      return null;
    }
  }

  /** "name-20261010-142501.png" for "name.png" (`more` after the time). */
  static String stamped(String safe, String more) {
    int dot = safe.lastIndexOf('.');
    String stem = dot > 0 ? safe.substring(0, dot) : safe;
    String ext = dot > 0 ? safe.substring(dot) : "";
    return stem + "-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(new java.util.Date()) + more + ext;
  }

  /**
   * Writes the file into the chosen folder (a document tree), which names a second copy
   * "name (1).ext" itself. Null when none is chosen or it cannot be written (permission gone, folder
   * removed): the file then goes to Download as before.
   */
  private static String toFolder(Context ctx, String safe, byte[] data) {
    String tree = ProgramFolder.get();
    if (tree == null || android.os.Build.VERSION.SDK_INT < 21) return null;
    return toTree(ctx, tree, ProgramFolder.label(), safe, data);
  }

  /** `safe` written into the picked folder `tree` (a document tree); where it went as people read it, or null. */
  static String toTree(Context ctx, String tree, String label, String safe, byte[] data) {
    return toTree(ctx, tree, label, null, safe, data);
  }

  /** As above, into the folder `sub` (a path, made when missing) in it. */
  static String toTree(Context ctx, String tree, String label, String sub, String safe, byte[] data) {
    if (tree == null || android.os.Build.VERSION.SDK_INT < 21) return null;
    try {
      android.net.Uri treeUri = android.net.Uri.parse(tree);
      // (A folder inside the allowed one: that folder, not the allowed one's top.)
      android.net.Uri dir = tree.contains("/document/") ? treeUri : android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri,
          android.provider.DocumentsContract.getTreeDocumentId(treeUri));
      android.net.Uri top = dir;
      String topLabel = label;
      android.net.Uri file = null;
      // (Twice at most: a folder found before and kept may be gone since, then it is looked for again.)
      for (int attempt = 0; attempt < 2 && file == null; attempt++) {
        dir = top;
        label = topLabel;
        if (sub != null) {
          for (String part : sub.split("/")) {
            if (part.isEmpty()) continue;
            // The folder found once kept (each file's save listed the whole folder again: thousands of answers, minutes of CPU).
            String key = treeUri + "|" + android.provider.DocumentsContract.getDocumentId(dir) + "|" + part;
            android.net.Uri child = attempt == 0 ? DIRS.get(key) : null;
            if (child == null) child = childDir(ctx, treeUri, dir, part);
            if (child == null) child = android.provider.DocumentsContract.createDocument(ctx.getContentResolver(), dir, android.provider.DocumentsContract.Document.MIME_TYPE_DIR, part);
            if (child == null) return null;
            DIRS.put(key, child);
            dir = child;
            label = label + "/" + part;
          }
        }
        try {
          file = android.provider.DocumentsContract.createDocument(ctx.getContentResolver(), dir, mimeOf(safe), safe);
        } catch (Exception gone) {
          file = null;
        }
        if (file == null && sub == null) break;
        if (file == null) DIRS.clear();
      }
      if (file == null) return null;
      // A write that fails leaves no empty file behind (it was saved elsewhere, and SogniChat found it "empty" later).
      boolean written = false;
      try {
        java.io.OutputStream os = ctx.getContentResolver().openOutputStream(file);
        if (os == null) return null;
        try {
          os.write(data);
        } finally {
          os.close();
        }
        written = true;
      } finally {
        if (!written) {
          try {
            android.provider.DocumentsContract.deleteDocument(ctx.getContentResolver(), file);
          } catch (Throwable ignored) {
            // left; nothing more to do here
          }
        }
      }
      String shown = label + "/" + safe;
      SAVED.put(shown, file.toString());
      return shown;
    } catch (Throwable ex) {
      treeError = ex.getMessage() == null ? ex.toString() : ex.getMessage();
      return null;
    }
  }

  /** The folders found in picked folders ({tree|parent|name} → the folder), so a run's files do not list the folder again each. */
  static final java.util.Map<String, android.net.Uri> DIRS = new java.util.concurrent.ConcurrentHashMap<String, android.net.Uri>();

  /** The folder `name` in `dir` (a document tree's folder), or null. */
  static android.net.Uri childDir(Context ctx, android.net.Uri treeUri, android.net.Uri dir, String name) {
    android.net.Uri kids = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, android.provider.DocumentsContract.getDocumentId(dir));
    try (android.database.Cursor c = ctx.getContentResolver().query(kids, new String[] {android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME, android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null)) {
      while (c != null && c.moveToNext()) {
        if (name.equals(c.getString(1)) && android.provider.DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))) {
          return android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0));
        }
      }
    } catch (Throwable ignored) {
      // none
    }
    return null;
  }

  /**
   * Android's own type for the extension (audio/mpeg for .mp3, audio/x-wav for .wav), so Downloads
   * keeps the extension last and numbers a second copy "name (1).mp3", not "name.mp3(1)".
   */
  static String mimeOf(String name) {
    String n = name.toLowerCase();
    // A prompt sheet as text/plain was saved as "name.prompt.txt": Download keeps the ending of a file of no known type.
    if (n.endsWith(".prompt")) return "application/octet-stream";
    int dot = n.lastIndexOf('.');
    String known = dot < 0 ? null : android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(n.substring(dot + 1));
    if (known != null) return known;
    if (n.endsWith(".mid") || n.endsWith(".midi")) return "audio/midi";
    if (n.endsWith(".mp3")) return "audio/mpeg";
    if (n.endsWith(".wav")) return "audio/x-wav";
    if (n.endsWith(".txt")) return "text/plain";
    return "application/octet-stream";
  }

  private static void write(File file, byte[] data) throws Exception {
    File parent = file.getParentFile();
    if (parent != null && !parent.isDirectory()) parent.mkdirs();
    FileOutputStream out = new FileOutputStream(file);
    try {
      out.write(data);
    } finally {
      out.close();
    }
  }

  private static void writeStream(File file, InputStream in) throws Exception {
    File parent = file.getParentFile();
    if (parent != null && !parent.isDirectory()) parent.mkdirs();
    File tmp = new File(file.getAbsolutePath() + ".part");
    FileOutputStream out = new FileOutputStream(tmp);
    try {
      byte[] buf = new byte[8192];
      int n;
      while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    } finally {
      out.close();
    }
    if (file.exists() && !file.delete()) {
      /* replace below */
    }
    if (!tmp.renameTo(file)) {
      write(file, read(tmp));
      tmp.delete();
    }
  }

  private static byte[] read(File file) throws Exception {
    java.io.FileInputStream in = new java.io.FileInputStream(file);
    try {
      ByteArrayOutputStream bos = new ByteArrayOutputStream();
      byte[] buf = new byte[4096];
      int n;
      while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
      return bos.toByteArray();
    } finally {
      in.close();
    }
  }

  private static void delete(File dir) {
    if (dir == null || !dir.exists()) return;
    File[] kids = dir.listFiles();
    if (kids != null) {
      for (File f : kids) {
        if (f.isDirectory()) delete(f);
        else f.delete();
      }
    }
    dir.delete();
  }
}
