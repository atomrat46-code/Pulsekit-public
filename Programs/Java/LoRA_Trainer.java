import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LoRA_Trainer: an SDXL LoRA from Pulsekit's rendered avatars, on this computer's NVIDIA GPU (kohya-ss sd-scripts).
 * The dataset step pairs each picture with its avatar text (its caption: the trigger word first, the text made short and
 * plain); the train step runs sd-scripts' sdxl_train_network.py on it, settings for 8-12 GB of video memory.
 *
 * Usage: java LoRA_Trainer [--step all] [--images <folder>] [--texts <folder>] [--subfolders] [--dataset <folder>] [--trigger pkchar] [--class_word woman] [--caption_chars 600] [--min_size 512] [--repeats 10] [--sd_scripts <folder>] [--python <file>] [--base_model <file>] [--output <folder>] [--name pk_avatars] [--resolution 1024] [--dim 16] [--alpha 8] [--learning_rate 1e-4] [--epochs 10] [--save_every 2] [--batch 1] [--unet_only] [--low_vram] [--cuda cu124] [--dry_run]
 *
 *   --step S             dataset (the folder only), train (an existing dataset), all (dataset, then train; default),
 *                        setup (sd-scripts downloaded into --sd_scripts and its Python packages installed: once).
 *   --images <folder>    the rendered pictures (X_Avatar_img12.png, Random_Avatar_..._img1.png...); _autosend ones left out.
 *   --texts <folder>     where their avatar texts are (X_Avatar12.txt, Random_Avatar_....txt); empty: beside the pictures.
 *   --subfolders         the folders' subfolders too.
 *   --dataset <folder>   the dataset made (img/<repeats>_<trigger>/ with each picture and its .txt). Default <images>/LoRA dataset.
 *   --trigger W          the word the LoRA learns (put it in a prompt to call it). Default pkchar.
 *   --class_word W       what it is, after the trigger ("pkchar woman, ..."). Default woman; none: left out.
 *   --caption_chars N    each caption at most N characters (SDXL reads about 225 tokens). Default 600.
 *   --min_size N         pictures smaller than N pixels on their short side left out. Default 512.
 *   --repeats N          each picture seen N times an epoch. Default 10.
 *   --sd_scripts <dir>   kohya-ss sd-scripts (git clone https://github.com/kohya-ss/sd-scripts; --step setup does it).
 *   --python <file>      its Python (default: its venv's, else python).
 *   --base_model <file>  the SDXL checkpoint trained on (.safetensors: SDXL base 1.0, or one made from it).
 *   --output <folder>    where the LoRA (.safetensors) goes. Default <dataset>/output.
 *   --name N             the LoRA's file name. Default pk_avatars.
 *   --resolution N       1024 (default, SDXL's own); 768 with little video memory.
 *   --dim N, --alpha N   the LoRA's size (default 16) and alpha (default 8).
 *   --learning_rate R    default 1e-4.
 *   --epochs N           default 10; --save_every N: a LoRA saved every N epochs too (default 2).
 *   --batch N            pictures a step (default 1).
 *   --unet_only          the text encoders not trained (less video memory; the trigger word still learnt through the U-Net).
 *   --low_vram           for 8 GB: --unet_only, 768, latents on disk, Adafactor.
 *   --cuda V             setup: the PyTorch CUDA build (cu124 default; cu121, cu118).
 *   --dry_run            train: the command said and written (train.bat / train.sh in the dataset), not run.
 *
 * A computer only (an NVIDIA GPU, Python 3.10). Plain Java 8.
 */
public final class LoRA_Trainer {
  private LoRA_Trainer() {}

  static final String USAGE = "Usage: java LoRA_Trainer [--step all] [--images <folder>] [--texts <folder>] [--subfolders] [--dataset <folder>] [--trigger pkchar] [--class_word woman] [--caption_chars 600] [--min_size 512] [--repeats 10] [--sd_scripts <folder>] [--python <file>] [--base_model <file>] [--output <folder>] [--name pk_avatars] [--resolution 1024] [--dim 16] [--alpha 8] [--learning_rate 1e-4] [--epochs 10] [--save_every 2] [--batch 1] [--unet_only] [--low_vram] [--cuda cu124] [--dry_run]";

  public static void main(String[] args) throws Exception {
    int code = run(args);
    if (code != 0 && System.getProperty("pulsekit.work") == null) System.exit(code);
  }

  static String arg(String[] a, String key, String def) {
    for (int i = 0; i + 1 < a.length; i++) if (a[i].equals(key)) return a[i + 1].trim().isEmpty() ? def : a[i + 1].trim();
    return def;
  }

  static boolean has(String[] a, String key) {
    for (String s : a) if (s.equals(key)) return true;
    return false;
  }

  static int num(String[] a, String key, int def) {
    try {
      return Integer.parseInt(arg(a, key, String.valueOf(def)));
    } catch (NumberFormatException ex) {
      System.out.println(key + ": not a number, " + def);
      return def;
    }
  }

  static boolean android() {
    String vm = System.getProperty("java.vm.name", "") + System.getProperty("java.vendor", "");
    return vm.toLowerCase(Locale.ROOT).contains("dalvik") || vm.toLowerCase(Locale.ROOT).contains("android");
  }

  static int run(String[] a) throws Exception {
    if (has(a, "--help") || has(a, "-h")) {
      System.out.println(USAGE);
      return 0;
    }
    String step = arg(a, "--step", "all").toLowerCase(Locale.ROOT);
    if (!Arrays.asList("all", "dataset", "train", "setup").contains(step)) {
      System.out.println("Failed: --step is dataset, train, all or setup (not " + step + ")");
      return 2;
    }
    if (android() && !step.equals("dataset")) {
      System.out.println("Failed: training needs a computer with an NVIDIA GPU (Pulsekit's desktop jar); on the phone only --step dataset");
      return 2;
    }
    if (step.equals("setup")) return setup(a);
    String images = arg(a, "--images", "");
    File dataset = new File(arg(a, "--dataset", images.isEmpty() ? "LoRA dataset" : new File(images, "LoRA dataset").getPath()));
    String trigger = arg(a, "--trigger", "pkchar").replaceAll("\\s+", "_");
    if (!step.equals("train")) {
      if (images.isEmpty()) {
        System.out.println("Failed: --images (the rendered pictures' folder) is needed for the dataset");
        return 2;
      }
      int made = dataset(a, new File(images), dataset, trigger);
      if (made < 0) return 1;
      if (made < 5) {
        System.out.println("Failed: " + made + " picture" + (made == 1 ? "" : "s") + " with a caption (at least 5; 20-100 is good)");
        return 1;
      }
      if (step.equals("dataset")) {
        System.out.println("Succeeded: dataset of " + made + " pictures in " + dataset.getPath());
        return 0;
      }
    }
    return train(a, dataset, trigger);
  }

  // ---- The dataset ----

  static final Pattern PICTURE = Pattern.compile("(?i).+\\.(png|jpe?g|webp)$");
  static final Pattern PART_PIC = Pattern.compile("(?i)^(.*)_(Avatar|Action|Background)_img(\\d+)(?:_.*)?\\.[a-z0-9]+$");
  static final Pattern IMG_PIC = Pattern.compile("(?i)^(.*?)_img\\d*(?:_.*)?\\.[a-z0-9]+$");

  static void list(File dir, boolean deep, List<File> out) {
    File[] fs = dir.listFiles();
    if (fs == null) return;
    Arrays.sort(fs);
    for (File f : fs) {
      if (f.isDirectory()) {
        if (deep && !f.getName().equals("LoRA dataset") && !f.getName().startsWith(".")) list(f, true, out);
      } else out.add(f);
    }
  }

  /** The text names a picture's caption may be in: its own name's, then its avatar text's ("X_Avatar_img12.png": X_Avatar12.txt). */
  static List<String> textNames(String picture) {
    List<String> out = new ArrayList<String>();
    out.add(picture.replaceAll("\\.[^.]+$", "") + ".txt");
    Matcher m = PART_PIC.matcher(picture);
    if (m.matches()) out.add(m.group(1) + "_" + m.group(2) + m.group(3) + ".txt");
    Matcher r = IMG_PIC.matcher(picture);
    if (r.matches()) out.add(r.group(1) + ".txt");
    return out;
  }

  /** An avatar text as a caption: plain phrases ("red hair in victory rolls, green eyes, ..."), at most `max` characters. */
  static String caption(String text, String trigger, String classWord, int max) {
    StringBuilder sb = new StringBuilder(trigger);
    if (!classWord.isEmpty()) sb.append(' ').append(classWord);
    for (String line : text.replace("\r", "").split("\n")) {
      String t = line.trim();
      // Headings ("**Appearance**", "**Randomized character**") are not described.
      if (t.isEmpty() || t.matches("^\\*\\*[^*]+\\*\\*:?$")) continue;
      t = t.replaceAll("^[*\\-+]\\s+", "").replaceAll("^\\*\\*[^*]+?:?\\*\\*:?\\s*", "").replace("**", "").replace("*", "").trim();
      for (String s : t.split("(?<=[.!?])\\s+")) {
        String p = s.replaceAll("[.!?]+$", "").replaceAll("(?i)^(?:she|her|the woman|the subject)\\s+(?:has|is|wears|is wearing)\\s+", "")
            .replaceAll("(?i)^(?:she|the woman|the subject)\\s+", "").replaceAll("\\s+", " ").trim();
        if (p.isEmpty()) continue;
        p = Character.toLowerCase(p.charAt(0)) + p.substring(1);
        if (sb.length() + 2 + p.length() > max) return sb.toString();
        sb.append(", ").append(p);
      }
    }
    return sb.toString();
  }

  /** Pictures and their captions into `dataset`/img/<repeats>_<trigger>/: how many; -1 when the folder is not there. */
  static int dataset(String[] a, File images, File dataset, String trigger) throws Exception {
    if (!images.isDirectory()) {
      System.out.println("Failed: " + images.getPath() + " is not a folder");
      return -1;
    }
    boolean deep = has(a, "--subfolders");
    String texts = arg(a, "--texts", "");
    String classWord = arg(a, "--class_word", "woman");
    if (classWord.equalsIgnoreCase("none")) classWord = "";
    int max = Math.max(80, num(a, "--caption_chars", 600)), minSize = num(a, "--min_size", 512), repeats = Math.max(1, num(a, "--repeats", 10));
    List<File> files = new ArrayList<File>();
    list(images, deep, files);
    Map<String, File> textFiles = new LinkedHashMap<String, File>();
    List<File> all = new ArrayList<File>(files);
    if (!texts.isEmpty()) {
      File t = new File(texts);
      if (!t.isDirectory()) System.out.println("Texts: " + texts + " is not a folder (the texts beside the pictures used)");
      else list(t, deep, all);
    }
    for (File f : all) if (f.getName().toLowerCase(Locale.ROOT).endsWith(".txt")) textFiles.put(f.getName().toLowerCase(Locale.ROOT), f);
    File into = new File(new File(dataset, "img"), repeats + "_" + trigger);
    if (into.isDirectory()) for (File old : into.listFiles()) old.delete();
    if (!into.isDirectory() && !into.mkdirs()) {
      System.out.println("Failed: could not make " + into.getPath());
      return -1;
    }
    System.out.println("LoRA_Trainer: dataset from " + images.getPath() + (texts.isEmpty() ? "" : " (texts from " + texts + ")"));
    int made = 0, noText = 0, small = 0, autosend = 0;
    Set<String> seenCaptions = new HashSet<String>();
    int same = 0;
    for (File f : files) {
      String n = f.getName();
      if (!PICTURE.matcher(n).matches()) continue;
      if (n.toLowerCase(Locale.ROOT).contains("_autosend")) {
        autosend++;
        continue;
      }
      File text = null;
      for (String want : textNames(n)) {
        text = textFiles.get(want.toLowerCase(Locale.ROOT));
        if (text != null) break;
      }
      if (text == null) {
        noText++;
        continue;
      }
      int[] size = size(f);
      if (size != null && Math.min(size[0], size[1]) < minSize) {
        small++;
        continue;
      }
      String cap = caption(new String(Files.readAllBytes(text.toPath()), StandardCharsets.UTF_8), trigger, classWord, max);
      if (!seenCaptions.add(cap)) same++;
      made++;
      String base = String.format(Locale.ROOT, "%04d", made) + "_" + n.replaceAll("\\.[^.]+$", "").replaceAll("[^A-Za-z0-9_-]+", "_");
      Files.copy(f.toPath(), new File(into, base + n.substring(n.lastIndexOf('.')).toLowerCase(Locale.ROOT)).toPath(), StandardCopyOption.REPLACE_EXISTING);
      Files.write(new File(into, base + ".txt").toPath(), cap.getBytes(StandardCharsets.UTF_8));
      if (made <= 3) System.out.println(made + ". " + n + " <- " + text.getName() + ": " + cap);
    }
    System.out.println("Dataset: " + made + " pictures with captions in " + into.getPath()
        + (noText > 0 ? "; " + noText + " without a text left out" : "") + (small > 0 ? "; " + small + " smaller than " + minSize + " px left out" : "")
        + (autosend > 0 ? "; " + autosend + " autosend pictures left out" : "") + (same > 0 ? "; " + same + " share a caption with another (the same avatar rendered again)" : ""));
    return made;
  }

  /** A PNG's or JPEG's size from its header (null: not read). */
  static int[] size(File f) {
    try {
      byte[] b = new byte[(int) Math.min(f.length(), 65536)];
      java.io.FileInputStream in = new java.io.FileInputStream(f);
      try {
        int got = 0;
        while (got < b.length) {
          int r = in.read(b, got, b.length - got);
          if (r < 0) break;
          got += r;
        }
      } finally {
        in.close();
      }
      if (b.length > 24 && (b[0] & 0xff) == 0x89 && b[1] == 'P') return new int[] {int32(b, 16), int32(b, 20)};
      if (b.length > 4 && (b[0] & 0xff) == 0xFF && (b[1] & 0xff) == 0xD8) {
        int i = 2;
        while (i + 9 < b.length) {
          if ((b[i] & 0xff) != 0xFF) return null;
          int marker = b[i + 1] & 0xff, len = ((b[i + 2] & 0xff) << 8) | (b[i + 3] & 0xff);
          if (marker >= 0xC0 && marker <= 0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC)
            return new int[] {((b[i + 7] & 0xff) << 8) | (b[i + 8] & 0xff), ((b[i + 5] & 0xff) << 8) | (b[i + 6] & 0xff)};
          i += 2 + len;
        }
      }
    } catch (Exception ignored) {
      // not read: kept
    }
    return null;
  }

  static int int32(byte[] b, int at) {
    return ((b[at] & 0xff) << 24) | ((b[at + 1] & 0xff) << 16) | ((b[at + 2] & 0xff) << 8) | (b[at + 3] & 0xff);
  }

  // ---- Training ----

  static boolean windows() {
    return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
  }

  static String python(String[] a, File scripts) {
    String given = arg(a, "--python", "");
    if (!given.isEmpty()) return given;
    File venv = new File(scripts, windows() ? "venv/Scripts/python.exe" : "venv/bin/python");
    return venv.isFile() ? venv.getPath() : windows() ? "python" : "python3";
  }

  /** sd-scripts' sdxl_train_network.py command for the dataset. */
  static List<String> command(String[] a, File dataset, File scripts) {
    dataset = dataset.getAbsoluteFile();
    scripts = scripts.getAbsoluteFile();
    String base = arg(a, "--base_model", "");
    if (!base.isEmpty()) base = new File(base).getAbsolutePath();
    boolean low = has(a, "--low_vram");
    int res = num(a, "--resolution", low ? 768 : 1024);
    File out = new File(arg(a, "--output", new File(dataset, "output").getPath())).getAbsoluteFile();
    String py = python(a, scripts);
    if (new File(py).isFile()) py = new File(py).getAbsolutePath();
    List<String> c = new ArrayList<String>(Arrays.asList(py, new File(scripts, "sdxl_train_network.py").getPath(),
        "--pretrained_model_name_or_path", base,
        "--train_data_dir", new File(dataset, "img").getPath(),
        "--output_dir", out.getPath(), "--output_name", arg(a, "--name", "pk_avatars"), "--save_model_as", "safetensors",
        "--caption_extension", ".txt", "--resolution", res + "," + res, "--enable_bucket", "--min_bucket_reso", "512", "--max_bucket_reso", String.valueOf(Math.max(1024, res)),
        "--network_module", "networks.lora", "--network_dim", String.valueOf(num(a, "--dim", 16)), "--network_alpha", String.valueOf(num(a, "--alpha", 8)),
        "--learning_rate", arg(a, "--learning_rate", "1e-4"), "--lr_scheduler", "cosine",
        "--max_train_epochs", String.valueOf(num(a, "--epochs", 10)), "--save_every_n_epochs", String.valueOf(num(a, "--save_every", 2)),
        "--train_batch_size", String.valueOf(num(a, "--batch", 1)), "--mixed_precision", "fp16", "--save_precision", "fp16",
        "--gradient_checkpointing", "--cache_latents", "--max_token_length", "225", "--sdpa", "--seed", "42"));
    if (low) c.addAll(Arrays.asList("--cache_latents_to_disk", "--optimizer_type", "Adafactor", "--optimizer_args", "scale_parameter=False", "relative_step=False", "warmup_init=False"));
    else c.addAll(Arrays.asList("--optimizer_type", "AdamW8bit"));
    if (low || has(a, "--unet_only")) c.addAll(Arrays.asList("--network_train_unet_only", "--cache_text_encoder_outputs"));
    return c;
  }

  static String quoted(List<String> cmd) {
    StringBuilder sb = new StringBuilder();
    for (String s : cmd) sb.append(sb.length() == 0 ? "" : " ").append(s.matches("[A-Za-z0-9_./:=,\\\\-]+") ? s : "\"" + s + "\"");
    return sb.toString();
  }

  static int train(String[] a, File dataset, String trigger) throws Exception {
    File img = new File(dataset, "img");
    int pictures = 0;
    File[] subs = img.listFiles();
    if (subs != null) for (File s : subs) {
      File[] fs = s.listFiles();
      if (fs != null) for (File f : fs) if (PICTURE.matcher(f.getName()).matches()) pictures++;
    }
    if (pictures == 0) {
      System.out.println("Failed: no dataset in " + dataset.getPath() + " (run --step dataset first)");
      return 1;
    }
    File scripts = new File(arg(a, "--sd_scripts", ""));
    String base = arg(a, "--base_model", "");
    List<String> cmd = command(a, dataset, scripts);
    // The command kept beside the dataset: run again by hand, or changed.
    File script = new File(dataset, windows() ? "train.bat" : "train.sh");
    String body = (windows() ? "@echo off\r\ncd /d \"" + scripts.getAbsolutePath() + "\"\r\n" : "#!/bin/sh\ncd \"" + scripts.getAbsolutePath() + "\"\n") + quoted(cmd) + (windows() ? "\r\n" : "\n");
    Files.write(script.toPath(), body.getBytes(StandardCharsets.UTF_8));
    script.setExecutable(true);
    System.out.println("Training: " + pictures + " pictures, trigger \"" + trigger + "\"; the command in " + script.getPath());
    System.out.println(quoted(cmd));
    if (has(a, "--dry_run")) {
      System.out.println("Succeeded: dry run (nothing trained); " + script.getName() + " written");
      return 0;
    }
    if (!new File(scripts, "sdxl_train_network.py").isFile()) {
      System.out.println("Failed: --sd_scripts is not kohya-ss sd-scripts (no sdxl_train_network.py in " + scripts.getPath() + "); --step setup gets it");
      return 2;
    }
    if (base.isEmpty() || !new File(base).isFile()) {
      System.out.println("Failed: --base_model (an SDXL .safetensors checkpoint) " + (base.isEmpty() ? "is needed" : "is not there: " + base));
      return 2;
    }
    File out = new File(arg(a, "--output", new File(dataset, "output").getPath())).getAbsoluteFile();
    out.mkdirs();
    int code = runProcess(cmd, scripts, true);
    if (code == Integer.MIN_VALUE) {
      System.out.println("Failed: stopped (the LoRAs saved so far are in " + out.getPath() + ")");
      return 1;
    }
    File lora = new File(out, arg(a, "--name", "pk_avatars") + ".safetensors");
    if (code != 0 || !lora.isFile()) {
      System.out.println("Failed: training ended with code " + code + (lora.isFile() ? "" : " (no " + lora.getName() + ")") + (outOfMemory ? "; the GPU ran out of memory: try Low VRAM (--low_vram) or --resolution 768" : ""));
      return 1;
    }
    System.out.println("LoRA: " + lora.getAbsolutePath() + " (" + (lora.length() / (1024 * 1024)) + " MB)");
    System.out.println("Succeeded: " + lora.getName() + "; put \"" + trigger + "\" in a prompt with this LoRA loaded");
    return 0;
  }

  /** The last process said it ran out of (video) memory. */
  static volatile boolean outOfMemory;

  /** A process run in `dir`, its output said (progress bars one line every few seconds); Stop ends it (MIN_VALUE). */
  static int runProcess(List<String> cmd, File dir, boolean progress) throws Exception {
    outOfMemory = false;
    ProcessBuilder pb = new ProcessBuilder(cmd);
    if (dir != null && dir.isDirectory()) pb.directory(dir);
    pb.redirectErrorStream(true);
    pb.environment().put("PYTHONUNBUFFERED", "1");
    final Process p = pb.start();
    Thread reader = new Thread(new Runnable() {
      public void run() {
        long shown = 0;
        try {
          java.io.InputStream in = p.getInputStream();
          StringBuilder line = new StringBuilder();
          for (int c; (c = in.read()) >= 0; ) {
            if (c != '\n' && c != '\r') {
              line.append((char) c);
              continue;
            }
            String l = line.toString().trim();
            line.setLength(0);
            if (l.isEmpty()) continue;
            // (A progress bar redrawn many times a second: one line every 5 s.)
            boolean bar = l.contains("it/s") || l.contains("s/it") || l.matches(".*\\d+%\\|.*");
            long now = System.currentTimeMillis();
            if (bar && now - shown < 5000) continue;
            if (bar) shown = now;
            if (l.contains("out of memory") || l.contains("OutOfMemoryError")) outOfMemory = true;
            System.out.println(l);
          }
        } catch (Exception ignored) {
          // the process ended
        }
      }
    }, "lora-output");
    reader.setDaemon(true);
    reader.start();
    try {
      while (true) {
        try {
          if (p.waitFor(1, java.util.concurrent.TimeUnit.SECONDS)) break;
        } catch (InterruptedException ex) {
          p.destroy();
          if (!p.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly();
          return Integer.MIN_VALUE;
        }
        if (Thread.currentThread().isInterrupted()) {
          p.destroy();
          return Integer.MIN_VALUE;
        }
      }
    } finally {
      reader.join(2000);
    }
    return p.exitValue();
  }

  // ---- Setup ----

  static int setup(String[] a) throws Exception {
    String where = arg(a, "--sd_scripts", "");
    if (where.isEmpty()) {
      System.out.println("Failed: --sd_scripts (the folder sd-scripts goes into, e.g. C:\\AI\\sd-scripts) is needed");
      return 2;
    }
    File scripts = new File(where);
    String cuda = arg(a, "--cuda", "cu124");
    String sys = arg(a, "--python", windows() ? "python" : "python3");
    List<List<String>> steps = new ArrayList<List<String>>();
    if (!new File(scripts, "sdxl_train_network.py").isFile()) steps.add(Arrays.asList("git", "clone", "--depth", "1", "https://github.com/kohya-ss/sd-scripts", scripts.getAbsolutePath()));
    String venvPy = new File(scripts, windows() ? "venv/Scripts/python.exe" : "venv/bin/python").getAbsolutePath();
    if (!new File(venvPy).isFile()) steps.add(Arrays.asList(sys, "-m", "venv", new File(scripts, "venv").getAbsolutePath()));
    steps.add(Arrays.asList(venvPy, "-m", "pip", "install", "--upgrade", "pip"));
    steps.add(Arrays.asList(venvPy, "-m", "pip", "install", "torch", "torchvision", "--index-url", "https://download.pytorch.org/whl/" + cuda));
    steps.add(Arrays.asList(venvPy, "-m", "pip", "install", "-r", "requirements.txt"));
    steps.add(Arrays.asList(venvPy, "-m", "pip", "install", "bitsandbytes"));
    System.out.println("LoRA_Trainer setup: kohya-ss sd-scripts in " + scripts.getAbsolutePath() + " (PyTorch " + cuda + "); takes a while (several GB)");
    for (List<String> s : steps) {
      System.out.println("> " + quoted(s));
      if (has(a, "--dry_run")) continue;
      File dir = s.get(0).equals("git") ? null : scripts;
      int code = runProcess(s, dir, true);
      if (code == Integer.MIN_VALUE) {
        System.out.println("Failed: stopped");
        return 1;
      }
      if (code != 0) {
        System.out.println("Failed: " + s.get(0).replaceAll("^.*[/\\\\]", "") + " ended with code " + code + " (git and Python 3.10 installed?)");
        return 1;
      }
    }
    System.out.println("Succeeded: sd-scripts ready; its Python: " + venvPy);
    return 0;
  }
}
