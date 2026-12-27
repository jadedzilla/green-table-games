package com.greentable.cards;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import com.greentable.app.Art;
import com.greentable.app.Chance;
import com.greentable.app.GameActivity;
import com.greentable.app.Sound;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.stream.Collectors;

/**
 * What the card games have in common: cards on the home screen, being stuck, and fireworks for a
 * win. Cards are {rank, suit}; rank 0 is the back.
 */
public abstract class CardActivity<G> extends GameActivity<G> {
    /** Does each suit have a color of its own? */
    protected abstract boolean four();

    /** Reads the deals that are known to work out. */
    protected final List<String> deals(String file) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open(file)))) {
            return r.lines().collect(Collectors.toList());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------- pictures ----------
    private static List<Bitmap> cards(List<int[]> list, float w, boolean four) {
        return list.parallelStream()
                .map(k -> CardArt.card(k[0], k[1], w, four))
                .collect(Collectors.toList());
    }

    private static void put(Canvas c, Bitmap b, float x, float y, double turn, float w, Paint p) {
        int pad = CardArt.pad(w);
        c.save();
        c.translate(x, y);
        c.rotate((float) Math.toDegrees(turn));
        c.drawBitmap(b, -w / 2 - pad, -w * CardArt.RATIO / 2 - pad, p);
        c.restore();
    }

    /** A hand of cards. */
    protected final View fan(int[]... list) {
        boolean four = four();
        return new Art.Picture(
                this,
                "fan" + four + Arrays.deepToString(list),
                (c, w, h) -> {
                    int n = list.length;
                    float far = (n - 1) / 2f, turn = far * .05f, sag = far * far * .03f;
                    // the space above the cards, and the larger one below for their shadow
                    float above = .04f + turn, below = .2f + turn + sag;
                    float cw = Math.min(h / (CardArt.RATIO + above + below), w / (n * .72f + .85f));
                    List<Bitmap> pics = cards(Arrays.asList(list), cw, four);
                    Paint p = smooth();
                    for (int i = 0; i < n; i++) {
                        float u = i - (n - 1) / 2f;
                        put(
                                c,
                                pics.get(i),
                                w / 2f + u * cw * .72f,
                                h / 2f + cw * (above - below) / 2 + u * u * cw * .03f,
                                u * .09,
                                cw,
                                p);
                    }
                });
    }

    /**
     * Loose cards along the bottom. The lowest row runs off the screen on purpose. back: the suit
     * whose back is used; seed: which way they happen to lie.
     */
    protected final View heap(int back, int seed) {
        boolean four = four();
        return new Art.Picture(
                this,
                "heap" + four,
                (c, w, h) -> {
                    float cw = w / (w > h ? 11.5f : 6.4f),
                            ch = cw * CardArt.RATIO,
                            floor = h - .284f * cw;
                    int cols = (int) Math.ceil(w / cw) + 1;
                    float[] cuts = {.86f, .7f, .58f, .66f};
                    DoubleSupplier r = Chance.rng(seed);
                    List<int[]> use = new ArrayList<>();
                    List<double[]> spots = new ArrayList<>();
                    for (int j = 3; j >= 0; j--)
                        for (int i = 0; i < cols; i++)
                            if (Art.heapHigh(i, cw, w, h, dp, cuts) > j) {
                                boolean up = r.getAsDouble() < .72;
                                int rank = 1 + (int) (r.getAsDouble() * 13),
                                        suit = (int) (r.getAsDouble() * 4);
                                use.add(up ? new int[] {rank, suit} : new int[] {0, back});
                                spots.add(
                                        new double[] {
                                            (i + .4 + r.getAsDouble() * .2) * cw
                                                    - cw * .1 * (j % 2),
                                            floor - ch * j * .56,
                                            (r.getAsDouble() - .5) * .55
                                        });
                            }
                    List<Bitmap> pics = cards(use, cw, four);
                    Paint p = smooth();
                    for (int i = 0; i < pics.size(); i++) {
                        double[] q = spots.get(i);
                        put(c, pics.get(i), (float) q[0], (float) q[1], q[2], cw, p);
                    }
                });
    }

    // ---------- how a deal ends ----------
    public final void stuckSoon() {
        soon(
                700,
                () -> {
                    busy = false;
                    stuck();
                });
    }

    public final void stuck() {
        List<Object[]> b = new ArrayList<>();
        if (canUndo(game())) b.add(new Object[] {"Undo last move", (Runnable) this::undo});
        b.add(new Object[] {"Restart this deal", (Runnable) () -> start(isDaily(game()), true)});
        b.add(new Object[] {"Keep looking", null});
        show(
                false,
                null,
                "No helpful moves left",
                new String[] {
                    "Step back a few moves and try another way, or start this deal again. It can be"
                            + " won."
                },
                null,
                true,
                b.toArray(new Object[0][]));
    }

    /** Fireworks after this wait, and then, or at a tap, what comes next. */
    protected final void party(int wait, Runnable next) {
        G g = game();
        boolean[] told = {false};
        Fireworks[] f = {null};
        Runnable tell =
                () -> {
                    if (told[0] || game() != g) return;
                    told[0] = true;
                    f[0].behind();
                    next.run();
                };
        soon(
                wait,
                () -> {
                    close();
                    play(Sound.WIN);
                    screen.addView(f[0] = new Fireworks(this, tell));
                    soon(Fireworks.SHOW, tell);
                });
    }

    protected static String total(int won) {
        return won > 1 ? won + " games won so far." : "Your first win!";
    }
}
