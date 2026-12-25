package com.greentable.app;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Short sounds, worked out from notes when first needed. Off the main thread, so a tap never waits for one. */
public final class Sound {
    private static final int RATE = 44100;
    /** A sound is a list of notes, each: pitch, start, length, loudness, 1 for a softer-edged triangle wave, 2 for a rush of noise, duller the lower its pitch. */
    public static final double[][] PICK = {{620, 0, .09, .12, 1}}, NO = {{150, 0, .14, .2, 1}},
        WIN = {{523, 0, .6, .18, 0}, {659, .11, .6, .18, 0}, {784, .22, .6, .18, 0}, {1047, .33, .6, .18, 0}, {1319, .44, .6, .18, 0}};
    private final Map<double[][], AudioTrack> tracks = new IdentityHashMap<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    void play(double[][] k) { if (!worker.isShutdown()) worker.execute(() -> { try { start(k); } catch (RuntimeException e) { /* no sound is better than no game */ } }); }
    private void start(double[][] k) {
        AudioTrack t = tracks.get(k);
        if (t == null) {
            short[] pcm = render(k);
            t = new AudioTrack.Builder().setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.length * 2)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).build();
            t.write(pcm, 0, pcm.length); tracks.put(k, t);
        } else { t.pause(); t.setPlaybackHeadPosition(0); }
        t.play();
    }
    private static short[] render(double[][] notes) {
        double end = 0; for (double[] n : notes) end = Math.max(end, n[1] + n[2]);
        double[] mix = new double[(int) ((end + .02) * RATE)];
        for (double[] n : notes) { double soft = 1 - Math.exp(-2 * Math.PI * n[0] / RATE), rush = 0; for (int i = 0, at = (int) (n[1] * RATE); i < n[2] * RATE && at + i < mix.length; i++) {
            double t = i / (double) RATE, turn = n[0] * t % 1, wave = n[4] == 2 ? (rush += soft * (Math.random() * 2 - 1 - rush)) * Math.sqrt((2 - soft) / soft) : n[4] == 0 ? Math.sin(2 * Math.PI * turn) : 1 - 4 * Math.abs((turn + .25) % 1 - .5);
            mix[at + i] += wave * (t < .008 ? n[3] * t / .008 : n[3] * Math.pow(.0005 / n[3], (t - .008) / (n[2] - .008)));
        } }
        short[] pcm = new short[mix.length]; for (int i = 0; i < pcm.length; i++) pcm[i] = (short) (Math.max(-1, Math.min(1, mix[i])) * 32000); return pcm;
    }
    void close() { worker.execute(() -> { for (AudioTrack t : tracks.values()) t.release(); }); worker.shutdown(); }
}
