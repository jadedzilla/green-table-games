package com.greentable.app;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Short sounds, worked out from notes when first needed. Off the main thread, so a tap never waits
 * for one.
 */
public final class Sound {
    private static final int RATE = 44100;

    /**
     * A sound is a list of notes, each: pitch, start, length, loudness, 1 for a softer-edged
     * triangle wave, 2 for a rush of noise, duller the lower its pitch, 3 for cardboard scraping
     * over cardboard, higher for its surface and lower for the hollow box, 4 for a rush that swells
     * and dies away.
     */
    public static final double[][] DROP = {{330, 0, .08, .14, 1}, {494, .04, .1, .1, 1}},
            SCORE = {{659, 0, .3, .16, 0}, {988, .09, .42, .16, 0}},
            MIX =
                    {
                        {300, 0, .09, .1, 1},
                        {360, .05, .09, .1, 1},
                        {430, .1, .09, .1, 1},
                        {510, .15, .09, .1, 1}
                    },
            PICK = {{620, 0, .09, .12, 1}},
            CLICK = {{3200, 0, .018, .16, 2}, {880, 0, .035, .16, 1}, {240, 0, .06, .26, 0}},
            SLIDE =
                    {
                        {1500, 0, .23, .12, 3},
                        {480, 0, .24, .17, 3},
                        {700, 0, .3, .07, 4},
                        {220, .01, .29, .105, 4},
                        {105, .205, .11, .15, 0},
                        {170, .21, .09, .16, 0},
                        {265, .21, .055, .08, 1},
                        {900, .21, .04, .08, 2}
                    },
            NO = {{150, 0, .14, .2, 1}},
            WIN =
                    {
                        {523, 0, .6, .18, 0},
                        {659, .11, .6, .18, 0},
                        {784, .22, .6, .18, 0},
                        {1047, .33, .6, .18, 0},
                        {1319, .44, .6, .18, 0}
                    };

    private final Map<double[][], AudioTrack> tracks = new IdentityHashMap<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    void play(double[][] k) {
        if (!worker.isShutdown())
            worker.execute(
                    () -> {
                        try {
                            start(k);
                        } catch (RuntimeException e) {
                            /* no sound is better than no game */
                        }
                    });
    }

    /** Works a sound out before it is needed, so that the first one is on time as well. */
    void ready(double[][] k) {
        if (!worker.isShutdown())
            worker.execute(
                    () -> {
                        try {
                            if (!tracks.containsKey(k)) make(k);
                        } catch (RuntimeException e) {
                            /* as above */
                        }
                    });
    }

    private void start(double[][] k) {
        AudioTrack t = tracks.get(k);
        if (t == null) t = make(k);
        else if (t.getPlayState() != AudioTrack.PLAYSTATE_STOPPED) {
            t.pause();
            t.setPlaybackHeadPosition(0);
        }
        t.play();
    }

    private AudioTrack make(double[][] k) {
        short[] pcm = render(k);
        AudioTrack t =
                new AudioTrack.Builder()
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(pcm.length * 2)
                        .setAudioAttributes(
                                new AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_GAME)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                        .build())
                        .setAudioFormat(
                                new AudioFormat.Builder()
                                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                        .setSampleRate(RATE)
                                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                        .build())
                        .build();
        t.write(pcm, 0, pcm.length);
        tracks.put(k, t);
        return t;
    }

    private static short[] render(double[][] notes) {
        double end = 0;
        for (double[] n : notes) end = Math.max(end, n[1] + n[2]);
        double[] mix = new double[(int) ((end + .02) * RATE)];
        for (double[] n : notes) {
            double soft = 1 - Math.exp(-2 * Math.PI * n[0] / RATE),
                    rush = 0,
                    low = 0,
                    dull = 0,
                    grip = 0;
            int next = 0;
            for (int i = 0, at = (int) (n[1] * RATE); i < n[2] * RATE && at + i < mix.length; i++) {
                double t = i / (double) RATE,
                        turn = n[0] * t % 1,
                        wave =
                                n[4] >= 2
                                        ? (rush += soft * (Math.random() * 2 - 1 - rush))
                                                * Math.sqrt((2 - soft) / soft)
                                        : n[4] == 0
                                                ? Math.sin(2 * Math.PI * turn)
                                                : 1 - 4 * Math.abs((turn + .25) % 1 - .5);
                if (n[4]
                        == 3) { // it catches and lets go, unevenly, many times a second; without
                                // its lowest and highest parts it is dry, not windy
                    if (--next <= 0) {
                        next = (int) (RATE * (.003 + .009 * Math.random()));
                        grip = .25 + .75 * Math.random() * Math.random() + .2 * Math.random();
                    } else grip *= 1 - 1 / (.0045 * RATE);
                    low += soft * .35 * (wave - low);
                    dull += Math.min(1, soft * 1.6) * (wave - low - dull);
                    wave = dull * grip * 2.1;
                    mix[at + i] +=
                            wave * n[3] * Math.min(1, t / .006) * Math.min(1, (n[2] - t) / .02);
                    continue;
                }
                mix[at + i] +=
                        wave
                                * (n[4] == 4
                                        ? n[3] * Math.pow(Math.sin(Math.PI * t / n[2]), 1.5)
                                        : t < .008
                                                ? n[3] * t / .008
                                                : n[3]
                                                        * Math.pow(
                                                                .0005 / n[3],
                                                                (t - .008) / (n[2] - .008)));
            }
        }
        short[] pcm = new short[mix.length];
        for (int i = 0; i < pcm.length; i++)
            pcm[i] = (short) (Math.max(-1, Math.min(1, mix[i])) * 32000);
        return pcm;
    }

    void close() {
        worker.execute(
                () -> {
                    for (AudioTrack t : tracks.values()) t.release();
                });
        worker.shutdown();
    }
}
