package com.greentable.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Pictures around the game: background, logo, icons, and anything slow to draw. */
public final class Art {
    private Art() {}

    /**
     * Slow drawing happens here, so the screen keeps answering taps meanwhile. Two at a time: a
     * game never waits for the home screen's heap.
     */
    public static final ExecutorService WORK =
            Executors.newFixedThreadPool(
                    2,
                    r -> {
                        Thread t = new Thread(r, "art");
                        t.setDaemon(true);
                        return t;
                    });

    /**
     * The table: a smooth fade out from the middle, with a faint nap of felt over it, or the grain
     * of wood.
     */
    static final class Table extends View {
        private final int[] colors;
        private final float y;
        private final boolean wood;
        private final Paint p = new Paint(Paint.DITHER_FLAG),
                over = new Paint(Paint.FILTER_BITMAP_FLAG);
        private static volatile Shader cloth, grain;

        Table(Context c, int[] colors, float y, boolean wood) {
            super(c);
            this.colors = colors;
            this.y = y;
            this.wood = wood;
        }

        @Override
        protected void onSizeChanged(int w, int h, int a, int b) {
            if (w > 0 && h > 0)
                p.setShader(
                        new RadialGradient(
                                w / 2f,
                                h * y,
                                (float) Math.hypot(w / 2f, h * (1 - y)),
                                colors,
                                new float[] {0, y < .4f ? .5f : .55f, 1},
                                Shader.TileMode.CLAMP));
        }

        /**
         * Each is the same everywhere, so it is read once, in the background; until then the table
         * is plain. The wood is only read if it is used, the cloth always: a board may be lined
         * with it.
         */
        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            need(this, wood);
        }

        static void need(View v, boolean wood) {
            if (cloth != null && (grain != null || !wood)) return;
            Context x = v.getContext();
            WORK.execute(
                    () -> {
                        try {
                            synchronized (Table.class) {
                                float dp = x.getResources().getDisplayMetrics().density;
                                if (wood && grain == null)
                                    grain =
                                            read(
                                                    x,
                                                    "wood.webp",
                                                    800 * dp,
                                                    false,
                                                    .35f,
                                                    0xFFE3B8,
                                                    .8f);
                                if (cloth == null)
                                    cloth =
                                            read(
                                                    x,
                                                    "felt.webp",
                                                    400 * dp,
                                                    true,
                                                    .13f,
                                                    0xFFFFFF,
                                                    .26f);
                            }
                            v.post(v.getRootView()::invalidate);
                            v.postInvalidate();
                        } catch (IOException e) {
                            /* the table stays plain */
                        }
                    });
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawPaint(p);
            Shader s = wood ? grain : cloth;
            if (s != null) {
                over.setShader(s);
                c.drawPaint(over);
            }
        }

        /**
         * The pictures are gray: lighter than the middle becomes a trace of light over the table's
         * color, darker a trace of black. sharp: scaled once, now, rather than whenever it is
         * drawn, which takes more memory.
         */
        private static Shader read(
                Context x, String file, float size, boolean sharp, float up, int light, float down)
                throws IOException {
            Bitmap b;
            try (InputStream in = x.getAssets().open(file)) {
                b = BitmapFactory.decodeStream(in);
            }
            if (b == null) throw new IOException(file);
            int n = sharp ? Math.round(size) : b.getWidth();
            if (n != b.getWidth()) b = Bitmap.createScaledBitmap(b, n, n, true);
            int[] a = new int[n * n];
            b.getPixels(a, 0, n, 0, 0, n, n);
            for (int i = 0; i < a.length; i++) {
                int v = (a[i] & 255) - 128;
                a[i] = v > 0 ? Math.round(v * up) << 24 | light : Math.round(-v * down) << 24;
            }
            BitmapShader s =
                    new BitmapShader(
                            Bitmap.createBitmap(a, n, n, Bitmap.Config.ARGB_8888),
                            Shader.TileMode.REPEAT,
                            Shader.TileMode.REPEAT);
            Matrix m = new Matrix();
            m.setScale(size / n, size / n);
            if (!sharp) s.setLocalMatrix(m);
            return s;
        }
    }

    /**
     * Green felt let into the wooden table, for the game to be played on. It lies behind these
     * views, wherever they are.
     */
    static final class Inlay extends View {
        private static final float OUT = 4,
                ROUND = 16; // how far it goes past the views, and its corners, in dp
        private final int[] colors;
        private final View[] under;
        private final float dp;
        private final RectF r = new RectF(), one = new RectF();
        private final Path shape = new Path();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG),
                shade = new Paint();
        private Shader light, top, side;

        Inlay(Context c, int[] colors, View... under) {
            super(c);
            this.colors = colors;
            this.under = under;
            dp = getResources().getDisplayMetrics().density;
            for (View v : under)
                v.addOnLayoutChangeListener((x, a, b, d, e, f, g, h, i) -> measure());
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            Table.need(this, false);
        }

        @Override
        protected void onSizeChanged(int w, int h, int a, int b) {
            measure();
        }

        private void measure() {
            int[] a = new int[2], b = new int[2];
            getLocationInWindow(b);
            r.setEmpty();
            for (View v : under) {
                if (v.getWidth() == 0 || getWidth() == 0) return;
                v.getLocationInWindow(a);
                one.set(
                        a[0] - b[0],
                        a[1] - b[1],
                        a[0] - b[0] + v.getWidth(),
                        a[1] - b[1] + v.getHeight());
                r.union(one);
            }
            r.inset(-OUT * dp, -OUT * dp);
            shape.rewind();
            shape.addRoundRect(r, ROUND * dp, ROUND * dp, Path.Direction.CW);
            float d = 9 * dp;
            light =
                    new RadialGradient(
                            r.centerX(),
                            r.centerY(),
                            (float) Math.hypot(r.width(), r.height()) / 2,
                            colors,
                            new float[] {0, .55f, 1},
                            Shader.TileMode.CLAMP);
            top =
                    new LinearGradient(
                            0, r.top, 0, r.top + d, 0x8C04120C, 0x0004120C, Shader.TileMode.CLAMP);
            side =
                    new LinearGradient(
                            r.left,
                            0,
                            r.left + d,
                            0,
                            0x8C04120C,
                            0x0004120C,
                            Shader.TileMode.CLAMP);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (light == null) return;
            float q = ROUND * dp, e = 1.6f * dp;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * dp);
            p.setColor(0x99FFEBCB);
            c.drawRoundRect(
                    r.left + e,
                    r.top + e,
                    r.right + e,
                    r.bottom + e,
                    q,
                    q,
                    p); // the far edge of the wood catches the light
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF000000);
            p.setShader(light);
            c.drawPath(shape, p);
            p.setShader(null);
            c.save();
            c.clipPath(shape);
            if (Table.cloth != null) {
                shade.setShader(Table.cloth);
                c.drawRect(r, shade);
            }
            shade.setShader(top);
            c.drawRect(r, shade);
            shade.setShader(side);
            c.drawRect(r, shade);
            c.restore(); // the wood stands higher, so its shadow falls on the felt
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f * dp);
            p.setColor(Pen.INK);
            c.drawPath(shape, p);
        }
    }

    /**
     * The nap of the felt, to lay over anything else made of it. Null until it has been read; then
     * this view is drawn again.
     */
    public static Shader nap(View v) {
        if (Table.cloth == null) Table.need(v, false);
        return Table.cloth;
    }

    /** The grain of the wooden table, or null until it has been read. */
    static Shader grain() {
        return Table.grain;
    }

    /**
     * A picture drawn once in the background, then faded in. The last few are kept, so coming back
     * to a screen is instant.
     */
    public static final class Picture extends View {
        public interface Maker {
            void draw(Canvas c, int w, int h);
        }

        private static final Map<String, Bitmap> KEPT =
                new LinkedHashMap<String, Bitmap>(8, .75f, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
                        return size() > 3;
                    }
                };
        private final String name;
        private final Maker maker;
        private volatile String want;
        private Bitmap pic;

        /** The name must differ for anything that looks different, apart from its size. */
        public Picture(Context c, String name, Maker maker) {
            super(c);
            this.name = c.getClass().getName() + name;
            this.maker = maker;
        }

        @Override
        protected void onSizeChanged(int w, int h, int a, int b) {
            make(w, h);
        }

        /**
         * A picture that was taken off the screen half made is started again when it comes back.
         */
        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (pic == null) make(getWidth(), getHeight());
        }

        private void make(int w, int h) {
            if (w <= 0 || h <= 0) return;
            String key = want = name + " " + w + "x" + h;
            pic = KEPT.get(key);
            if (pic != null) {
                setAlpha(1);
                return;
            }
            setAlpha(0);
            WORK.execute(
                    () -> {
                        if (!key.equals(want)) return;
                        Bitmap made = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                        maker.draw(new Canvas(made), w, h);
                        post(
                                () -> {
                                    if (!key.equals(want)) return;
                                    KEPT.put(key, pic = made);
                                    invalidate();
                                    animate().alpha(1).setDuration(150);
                                });
                    });
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            want = null;
        }

        @Override
        protected void onDraw(Canvas c) {
            if (pic != null) c.drawBitmap(pic, 0, 0, null);
        }
    }

    /**
     * The home screen's heap is higher at the edges. How many pieces high column i is; cuts are
     * where it steps down, as shares of the half width.
     */
    public static int heapHigh(int i, float piece, int w, int h, float dp, float[] cuts) {
        float far = Math.abs((i + .5f) * piece - w / 2f), u = far / w * 2;
        if (w <= h) return u > cuts[3] ? 3 : 2;
        if (far - piece * .8f < Math.min(GameActivity.MENU * dp, w * .86f) / 2)
            return h <= 480 * dp
                    ? 0
                    : 1; // it stays clear of the buttons, and on short screens of what is under
                         // them
        return u > cuts[0] ? 4 : u > cuts[1] ? 3 : 2;
    }

    /** The game's name in thick letters under a ribbon. The outlines come from art/<game>.svg. */
    public static final class Logo extends View {
        private final String game;
        final float width;
        private final int[] fade;
        private final Consumer<Pen> emblem;
        private Bitmap pic;

        /**
         * The game's name as in its outlines, width of the drawing, the fade on the letters' sides
         * from the middle out, and the small picture drawn over one of the letters.
         */
        public Logo(Context c, String game, float width, int[] fade, Consumer<Pen> emblem) {
            super(c);
            this.game = game;
            this.width = width;
            this.fade = fade;
            this.emblem = emblem;
            setContentDescription(
                    "Green Table "
                            + game.substring(0, 1).toUpperCase(Locale.US)
                            + game.substring(1));
        }

        private Path part(String name) {
            return Pen.outline(game + "-" + name);
        }

        @Override
        protected void onSizeChanged(int w, int h, int a, int b) {
            if (w <= 0 || h <= 0) return;
            pic = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(pic);
            float s = Math.min(w / width, h / 261.6f);
            c.translate(w / 2f, h / 2f);
            c.scale(s, s);
            c.translate(0, 222.6f - 261.6f / 2);
            paint(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            if (pic != null) c.drawBitmap(pic, 0, 0, null);
        }

        private void paint(Canvas c) {
            Path word = part("word");
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStrokeJoin(Paint.Join.ROUND);
            Pen g = new Pen(c);
            Path wall = part("wall");
            g.fill(part("ink"), Pen.INK);
            // one fade across the whole word, as wide as in make-logo.py
            p.setShader(across(fade, width * .8f, 247.8f, -73.2f));
            c.drawPath(wall, p);
            g.fill(wall, 0x73000000 | Pen.INK & 0xFFFFFF);
            c.drawPath(part("lit"), p);
            p.setShader(null);
            p.setColor(0xFFD3DEDB);
            c.drawPath(word, p);
            // white, with shade left along the outline: widest at the lower right, none at the
            // upper left
            c.save();
            c.clipPath(word);
            c.translate(-1.9f, -1.9f);
            p.setColor(0xFFFFFFFF);
            c.drawPath(word, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3.8f);
            p.setColor(0xFFD3DEDB);
            c.drawPath(word, p);
            c.restore();
            c.save();
            emblem.accept(g);
            c.restore();
            String[] name = {"tails", "folds", "band"};
            int[] col = {0xFFCF8F1D, 0xFF7D4F0C, 0xFFFFFFFF};
            p.setStrokeWidth(5);
            for (int i = 0; i < 3; i++) {
                Path d = part(name[i]);
                p.setStyle(Paint.Style.FILL);
                p.setColor(col[i]);
                if (i == 2) {
                    RectF b = new RectF();
                    d.computeBounds(b, true);
                    p.setShader(
                            across(
                                    new int[] {0xFFFFD869, 0xFFECAE2D, 0xFFA56A0C},
                                    b.right * 1.6f,
                                    110,
                                    -170));
                } // the ribbon fades too
                c.drawPath(d, p);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(Pen.INK);
                c.drawPath(d, p);
            }
            g.fill(part("text"), Pen.INK);
        }

        private static Shader across(int[] fade, float rx, float ry, float y) {
            Shader s =
                    new RadialGradient(
                            0, 0, 1, fade, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(rx, ry);
            m.postTranslate(0, y);
            s.setLocalMatrix(m);
            return s;
        }
    }

    public enum Icon {
        HOME("M4 11L12 4L20 11M6 10V20H18V10"),
        MENU("M4 7H20M4 12H20M4 17H20"),
        UNDO("M9 5L4 10L9 15M4 10H14A5.5 5.5 0 0 1 14 21H10"),
        HINT("M9 17H15M10 21H14M9 17Q9 14.5 7.5 13M16.5 13Q15 14.5 15 17"),
        SHUFFLE("M3 7H7L17 17H21M3 17H7L10 14M14 10L17 7H21M18 4L21 7L18 10M18 14L21 17L18 20"),
        DEAL("M5 4H14V16H5ZM17 8H19V20H10V19"),
        SWAP("M20 8H4L8 4M4 16H20L16 20"),
        DONE("M4 13L9.5 18.5L20 6"),
        CANCEL("M6 6L18 18M18 6L6 18"),
        NEW("M12 5V19M5 12H19");
        final Path path;

        Icon(String d) {
            path = Pen.path(d);
            if (ordinal() == 3) path.addArc(new RectF(5.5f, 1.81f, 18.5f, 14.81f), 133.8f, 272.4f);
        }
    }

    static final class IconView extends View {
        private final Icon icon;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        IconView(Context c, Icon i, int color) {
            super(c);
            icon = i;
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.4f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }

        void color(int color) {
            p.setColor(color);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = getWidth() / 24f;
            c.scale(s, s);
            c.drawPath(icon.path, p);
        }
    }

    /** Darkens the edges of a board that lies in a frame, where the frame keeps the light out. */
    public static void nook(Canvas c, RectF b, float deep) {
        Paint p = new Paint();
        int dark = 0x52081812, none = 0x00081812;
        float[][] e = {
            {b.left, b.top, b.right, b.top + deep, 0, b.top, 0, b.top + deep},
            {b.left, b.bottom - deep, b.right, b.bottom, 0, b.bottom, 0, b.bottom - deep},
            {b.left, b.top, b.left + deep, b.bottom, b.left, 0, b.left + deep, 0},
            {b.right - deep, b.top, b.right, b.bottom, b.right, 0, b.right - deep, 0}
        };
        for (float[] k : e) {
            p.setShader(
                    new LinearGradient(
                            k[4],
                            k[5],
                            k[6],
                            k[7],
                            new int[] {dark, dark & 0xFFFFFF | 0x16000000, none},
                            new float[] {0, .45f, 1},
                            Shader.TileMode.CLAMP));
            c.drawRect(k[0], k[1], k[2], k[3], p);
        }
    }

    public static final int[] WOOD = {0xFF5A3218, 0xFF41220F, 0xFF7B4826, 0xFF94603A};

    /**
     * The solid slab a board's squares lie in, lit like the pieces: from the upper left. It is left
     * open where they will cover it, which saves most of the work. wide: how far it reaches past
     * the squares; s: the side of a square; col: its side, lower side, face and lit edge.
     */
    public static void frame(Canvas c, RectF b, float wide, float s, float dp, int[] col) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float o = 2.2f * dp,
                d = s * .1f,
                r = s * .2f,
                step = Math.max(1, d / 12),
                g = d + o + 3 * dp;
        RectF f = new RectF(b.left - wide, b.top - wide, b.right + wide, b.bottom + wide);
        c.save();
        c.clipOutRect(b.left + 2, b.top + 2, b.right - 2, b.bottom - 2);
        Pen.shadow(c, f.left + d, f.top + d, f.right + g, f.bottom + g, r, s * .13f, .5f);
        Pen.shadow(c, f.left + d, f.top + d, f.right + d, f.bottom + d, r, s * .26f, .32f);
        Pen.shadow(c, f.left + d, f.top + d, f.right + d + o, f.bottom + d + o, r, s * .06f, .5f);
        p.setColor(Pen.INK);
        for (float k = 0; k <= d; k += step)
            c.drawRoundRect(
                    f.left - o + k,
                    f.top - o + k,
                    f.right + o + k,
                    f.bottom + o + k,
                    r + o,
                    r + o,
                    p);
        for (float k = d; k > 0; k -= step) {
            p.setColor(col[k > d / 2 ? 1 : 0]);
            c.drawRoundRect(f.left + k, f.top + k, f.right + k, f.bottom + k, r, r, p);
        }
        p.setColor(col[2]);
        c.drawRoundRect(f, r, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * dp);
        p.setColor(col[3]);
        f.inset(1.5f * dp, 1.5f * dp);
        c.drawRoundRect(f, r, r, p);
        c.restore();
    }
}
