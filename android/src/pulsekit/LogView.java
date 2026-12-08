package pulsekit;

/**
 * PyJav's output: the run's lines shown with the newest first (Output's long press: Oldest first puts them back),
 * while the text it holds (getText) stays in the order written, as Save, Copy and the run read it.
 */
final class LogView extends android.widget.TextView {
    static final String KEY = "pk-output-newest-first";
    /** Newest first (the default), as kept in the app's settings. */
    static volatile boolean newestFirst = true;
    private CharSequence logical;

    LogView(android.content.Context ctx) {
        super(ctx);
    }

    static void load(android.content.Context ctx) {
        newestFirst = ctx.getSharedPreferences(MainActivity.UI_PREFS, 0).getBoolean(KEY, true);
    }

    static void set(android.content.Context ctx, boolean on) {
        newestFirst = on;
        ctx.getSharedPreferences(MainActivity.UI_PREFS, 0).edit().putBoolean(KEY, on).apply();
    }

    /** The lines the other way round (the newest, written last, at the top). */
    static String reversed(CharSequence text) {
        String[] lines = String.valueOf(text).split("\n", -1);
        // (A block, an answer, kept in reading order: one unit of its lines, its marks left out.)
        java.util.List<String> units = new java.util.ArrayList<String>();
        StringBuilder block = null;
        for (String l : lines) {
            if (block == null && l.equals(pulsekit.JavaRun.BLOCK)) {
                block = new StringBuilder();
                continue;
            }
            if (block != null) {
                if (l.equals(pulsekit.JavaRun.BLOCK_END)) {
                    units.add(block.toString());
                    block = null;
                } else block.append(block.length() == 0 ? "" : "\n").append(l);
                continue;
            }
            units.add(l);
        }
        if (block != null) units.add(block.toString());
        StringBuilder sb = new StringBuilder();
        for (int i = units.size() - 1; i >= 0; i--) {
            sb.append(units.get(i));
            if (i > 0) sb.append('\n');
        }
        return sb.toString();
    }

    /** At most this much of the output shown (its newest part): a long run's whole output laid out again for each line ran Pulsekit out of memory. Save and Copy have it all. */
    static final int SHOWN = 120000;
    static final String EARLIER = "\u2026 (the earlier lines: Save or Copy has the whole output)";

    /** The newest SHOWN characters of `text`, from a line's start, with a line saying so. */
    static String newest(CharSequence text) {
        String t = String.valueOf(text);
        if (t.length() <= SHOWN) return t;
        int from = t.indexOf('\n', t.length() - SHOWN);
        return EARLIER + "\n" + t.substring(from < 0 ? t.length() - SHOWN : from + 1);
    }

    @Override
    public void setText(CharSequence text, BufferType type) {
        this.logical = text == null ? "" : text;
        CharSequence shown = this.logical.length() > SHOWN ? newest(this.logical) : this.logical;
        super.setText(newestFirst ? reversed(shown) : String.valueOf(shown).replace(pulsekit.JavaRun.BLOCK_END + "\n", "").replace(pulsekit.JavaRun.BLOCK_END, "").replace(pulsekit.JavaRun.BLOCK + "\n", ""), type);
    }

    /** Shown again in the order now set. */
    void repaint() {
        this.setText(this.getText());
    }

    @Override
    public CharSequence getText() {
        return this.logical == null ? super.getText() : this.logical;
    }
}
