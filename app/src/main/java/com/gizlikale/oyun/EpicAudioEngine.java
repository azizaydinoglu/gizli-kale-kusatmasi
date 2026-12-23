package com.gizlikale.oyun;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Epik ortacag macera muzigi (acilip kapanabilir) + kalkan/kilic carpismasi,
 * geri sayim davulu, hayalet laneti ve altin zafer fanfarlari!
 */
public class EpicAudioEngine {

    private static final int SAMPLE_RATE = 22050;
    private final ExecutorService sfxExecutor = Executors.newFixedThreadPool(2);
    private volatile boolean sfxMuted = false;
    private volatile boolean musicPlaying = false;
    private Thread musicThread = null;

    public boolean isSfxMuted() { return sfxMuted; }
    public boolean isMusicPlaying() { return musicPlaying; }
    public void toggleSfx() { sfxMuted = !sfxMuted; }

    public synchronized void toggleMusic() {
        if (musicPlaying) stopMusic();
        else startMusic();
    }

    public synchronized void startMusic() {
        if (musicPlaying) return;
        musicPlaying = true;
        musicThread = new Thread(new Runnable() {
            @Override
            public void run() {
                // Neseli ortacag krallik arp/lavta melodisi (D Dorian)
                double[] notes = new double[]{
                        293.66, 349.23, 440.00, 392.00, 440.00, 523.25, 440.00, 349.23,
                        329.63, 392.00, 440.00, 349.23, 329.63, 293.66, 329.63, 293.66
                };
                int noteMs = 260;
                int count = (SAMPLE_RATE * noteMs) / 1000;
                short[] buf = new short[count];

                AudioTrack track = null;
                try {
                    int minBuf = AudioTrack.getMinBufferSize(
                            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
                    @SuppressWarnings("deprecation")
                    AudioTrack t = new AudioTrack(
                            AudioManager.STREAM_MUSIC,
                            SAMPLE_RATE,
                            AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            Math.max(minBuf, count * 4),
                            AudioTrack.MODE_STREAM
                    );
                    track = t;
                    track.play();

                    int idx = 0;
                    while (musicPlaying) {
                        double freq = notes[idx % notes.length];
                        idx++;
                        for (int i = 0; i < count; i++) {
                            double env = Math.exp(-4.2 * i / count);
                            double val = Math.sin(2.0 * Math.PI * i * freq / SAMPLE_RATE)
                                    + 0.30 * Math.sin(4.0 * Math.PI * i * freq / SAMPLE_RATE);
                            buf[i] = (short) (val * 3000.0 * env);
                        }
                        track.write(buf, 0, buf.length);
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (track != null) {
                        try { track.stop(); } catch (Throwable ignored) {}
                        try { track.release(); } catch (Throwable ignored) {}
                    }
                }
            }
        });
        musicThread.start();
    }

    public synchronized void stopMusic() {
        musicPlaying = false;
        if (musicThread != null) {
            musicThread.interrupt();
            musicThread = null;
        }
    }

    // ==================== SES EFEKTLERI ====================

    public void playClick() {
        playNotes(new double[]{680}, new int[]{45});
    }

    public void playCardLock() {
        playNotes(new double[]{440, 660}, new int[]{55, 85});
    }

    public void playClash() {
        // Metalik kalkan/kilic carpismasi + simsek
        playSweep(1400, 180, 290);
    }

    public void playGoldWin() {
        // Kraliyet trompet fanfari
        playNotes(new double[]{523.25, 659.25, 783.99, 1046.5}, new int[]{85, 85, 85, 220});
    }

    public void playCurse() {
        // Hayalet ugultusu (alkalin inen dalga)
        playSweep(640, 170, 420);
    }

    public void playRollover() {
        playNotes(new double[]{392, 466, 587, 466}, new int[]{90, 90, 110, 140});
    }

    public void playVictory() {
        playNotes(new double[]{440, 554.37, 659.25, 880, 659.25, 880},
                new int[]{95, 95, 95, 160, 95, 320});
    }

    private void playNotes(final double[] freqs, final int[] dursMs) {
        if (sfxMuted) return;
        sfxExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    int total = 0;
                    for (int ms : dursMs) total += (SAMPLE_RATE * ms) / 1000;
                    short[] pcm = new short[total];
                    int off = 0;
                    for (int n = 0; n < freqs.length; n++) {
                        int cnt = (SAMPLE_RATE * dursMs[n]) / 1000;
                        double f = freqs[n];
                        for (int i = 0; i < cnt; i++) {
                            double env = 1.0;
                            if (i < 110) env = i / 110.0;
                            else if (i > cnt - 220) env = Math.max(0, (cnt - i) / 220.0);
                            pcm[off + i] = (short) (Math.sin(2.0 * Math.PI * i * f / SAMPLE_RATE) * 13500.0 * env);
                        }
                        off += cnt;
                    }
                    playPcm(pcm);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private void playSweep(final double startFreq, final double endFreq, final int durationMs) {
        if (sfxMuted) return;
        sfxExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    int count = (SAMPLE_RATE * durationMs) / 1000;
                    short[] pcm = new short[count];
                    double phase = 0;
                    for (int i = 0; i < count; i++) {
                        double t = i / (double) count;
                        double freq = startFreq + (endFreq - startFreq) * t;
                        phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
                        double env = Math.min(1.0, i / 90.0) * Math.min(1.0, (count - i) / 200.0);
                        pcm[i] = (short) (Math.sin(phase) * 13500.0 * env);
                    }
                    playPcm(pcm);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private void playPcm(short[] pcm) throws InterruptedException {
        @SuppressWarnings("deprecation")
        AudioTrack track = new AudioTrack(
                AudioManager.STREAM_MUSIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                pcm.length * 2,
                AudioTrack.MODE_STATIC
        );
        track.write(pcm, 0, pcm.length);
        track.play();
        Thread.sleep(Math.max(90, (pcm.length * 1000L) / SAMPLE_RATE + 50));
        track.stop();
        track.release();
    }

    public void shutdown() {
        stopMusic();
        sfxExecutor.shutdownNow();
    }
}
