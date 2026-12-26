package com.greentable.app;

import android.content.res.AssetManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Draws flat shapes from short SVG-style path text. */
public final class Pen {
    public static final int INK = 0xFF10231D;
    public static Typeface regular, bold;
    private static final Map<String, String> drawn = new ConcurrentHashMap<>();
    private static final Map<String, Path> outlines = new ConcurrentHashMap<>();
    private static final Set<String> loaded = new HashSet<>();

    /**
     * Reads the fonts and the text of this game's outlines, which are named after it, once each.
     */
    static synchronized void load(AssetManager a, String game) {
        if (regular == null) {
            bold = Typeface.createFromAsset(a, "bold.ttf");
            regular = Typeface.createFromAsset(a, "regular.ttf");
        }
        if (!loaded.add(game)) return;
        try (BufferedReader r =
                new BufferedReader(new InputStreamReader(a.open(game + ".txt"), "UTF-8"))) {
            for (String s; (s = r.readLine()) != null; ) {
                int t = s.indexOf('\t');
                drawn.put(s.substring(0, t), s.substring(t + 1));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * A soft shadow of a rounded box: thin layers, from a little smaller than the box to a little
     * larger, that fade out over twice the blur. dark: how dark its middle is, from 0 to 1.
     */
    public static void shadow(
            Canvas c, float l, float t, float r, float b, float round, float blur, float dark) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int n = (int) Math.max(8, Math.min(40, blur * 2));
        p.setColor(0x081812);
        p.setAlpha(Math.round(255 * (1 - (float) Math.pow(1 - dark, 1.0 / n))));
        for (int i = 0; i < n; i++) {
            float g = blur * (float) (Math.asin(2 * (i + .5) / n - 1) * 2 / Math.PI),
                    k = Math.max(0, round + g);
            c.drawRoundRect(l - g, t - g, r + g, b + g, k, k, p);
        }
    }

    /**
     * Worked out when it is first asked for: a game has hundreds, and needs only a few to begin
     * with.
     */
    public static Path outline(String name) {
        return outlines.computeIfAbsent(
                name,
                n -> {
                    String d = drawn.get(n);
                    return d == null ? null : path(d);
                });
    }

    public final Canvas c;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Pen(Canvas c) {
        this.c = c;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    /** White inside a symbol isn't paint: it is left uncarved, level with the face. */
    private Paint ink(int color, float line) {
        p.setColor(color);
        p.setXfermode(
                color == Color.WHITE ? new PorterDuffXfermode(PorterDuff.Mode.DST_OUT) : null);
        p.setStyle(line > 0 ? Paint.Style.STROKE : Paint.Style.FILL);
        p.setStrokeWidth(line);
        return p;
    }

    public void fill(Path d, int color) {
        c.drawPath(d, ink(color, 0));
    }

    public void fill(String d, int color) {
        fill(path(d), color);
    }

    public void line(Path d, int color, float w) {
        c.drawPath(d, ink(color, w));
    }

    public void line(String d, int color, float w) {
        line(path(d), color, w);
    }

    public void dot(double x, double y, double r, int color) {
        c.drawCircle((float) x, (float) y, (float) r, ink(color, 0));
    }

    public void box(float x, float y, float w, float h, float r, int color, float line) {
        c.drawRoundRect(x, y, x + w, y + h, r, r, ink(color, line));
    }

    public void oval(double x, double y, double rx, double ry, int color) {
        c.drawOval(
                (float) (x - rx),
                (float) (y - ry),
                (float) (x + rx),
                (float) (y + ry),
                ink(color, 0));
    }

    public void text(String s, float x, float y, float size, int color) {
        Paint q = ink(color, 0);
        q.setTypeface(bold);
        q.setTextSize(size);
        q.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, x, y, q);
    }

    private static final Pattern PART = Pattern.compile("[A-Z]|-?(?:\\d+\\.?\\d*|\\.\\d+)");

    /** Reads the few absolute commands the drawings use: M L H V Q C Z, and A for half circles. */
    public static Path path(String d) {
        Path o = new Path();
        Matcher m = PART.matcher(d);
        char cmd = 'M';
        float x = 0, y = 0;
        float[] v = new float[7];
        int n = 0;
        while (m.find()) {
            String t = m.group();
            char k = t.charAt(0);
            if (k >= 'A') {
                cmd = k;
                n = 0;
                if (k == 'Z') o.close();
                continue;
            }
            v[n++] = Float.parseFloat(t);
            if (n
                    < (cmd == 'H' || cmd == 'V'
                            ? 1
                            : cmd == 'Q' ? 4 : cmd == 'C' ? 6 : cmd == 'A' ? 7 : 2)) continue;
            n = 0;
            switch (cmd) {
                case 'M':
                    o.moveTo(x = v[0], y = v[1]);
                    cmd = 'L';
                    break;
                case 'L':
                    o.lineTo(x = v[0], y = v[1]);
                    break;
                case 'H':
                    o.lineTo(x = v[0], y);
                    break;
                case 'V':
                    o.lineTo(x, y = v[0]);
                    break;
                case 'Q':
                    o.quadTo(v[0], v[1], x = v[2], y = v[3]);
                    break;
                case 'C':
                    o.cubicTo(v[0], v[1], v[2], v[3], x = v[4], y = v[5]);
                    break;
                case 'A':
                    {
                        float cx = (x + v[5]) / 2, cy = (y + v[6]) / 2, r = v[0];
                        o.arcTo(
                                new RectF(cx - r, cy - r, cx + r, cy + r),
                                (float) Math.toDegrees(Math.atan2(y - cy, x - cx)),
                                180);
                        x = v[5];
                        y = v[6];
                        break;
                    }
                default:
                    throw new IllegalArgumentException(d);
            }
        }
        return o;
    }
}
