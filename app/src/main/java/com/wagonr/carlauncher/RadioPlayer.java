package com.wagonr.carlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

/** Built-in internet radio. */
final class RadioPlayer {
    static final int STOPPED = 0, BUFFERING = 1, LIVE = 2, ERROR = 3;
    static final String[] STATE_NAMES = {"STOPPED", "BUFFERING…", "LIVE", "ERROR"};
    static final String[] CATEGORIES = {"Telugu", "Kannada", "Tamil", "Hindi", "English"};

    static final class Station {
        final String name, tag, url;
        Station(String n, String t, String u) { name = n; tag = t; url = u; }
    }

    private static Station s(String n, String t, String u) { return new Station(n, t, u); }

    static final Station[][] STATIONS = {
        {
            s("FM Rainbow", "101.9 FM · Hyderabad", "https://d1cvqgmbcpg5yn.cloudfront.net/3a02c5c035815bb9/3a02c5c035815bb9.m3u8"),
            s("Vividh Bharati", "102.8 FM · Telugu", "https://d1tmej9eu7kw5c.cloudfront.net/89969ad91f106dde/89969ad91f106dde.m3u8"),
            s("Akashvani Hyderabad", "Telugu · Hyderabad", "https://d1tmej9eu7kw5c.cloudfront.net/1c701f7b70df2568/1c701f7b70df2568.m3u8"),
            s("TORi Live Radio", "Telugu · Hits", "http://173.203.133.187:9700/;stream/1"),
            s("90s Super Hits", "Telugu · Retro", "https://stream.zeno.fm/zuu89d1pgzzuv"),
            s("AP 9 FM", "Telugu · Music", "https://stream.ap9fm.in/radio/8000/radio.mp3"),
        },
        {
            s("FM Rainbow Bangalore", "101.3 FM · Kannada", "https://d3r9rhourdc02u.cloudfront.net/assets/radio/airbang02/air034_Auto.m3u8"),
            s("Vividh Bharati Kannada", "102.9 FM · Kannada", "https://d3r9rhourdc02u.cloudfront.net/assets/radio/airbang03/air035_Auto.m3u8"),
            s("Amruthavarshini", "100.1 FM · Classical", "https://d3r9rhourdc02u.cloudfront.net/assets/radio/airbang05/air037_Auto.m3u8"),
            s("Akashvani Karnataka", "Kannada · Bangalore", "https://d3r9rhourdc02u.cloudfront.net/assets/radio/airbang01/air033_Auto.m3u8"),
            s("Kannada Hits", "Kannada · Hits", "https://stream.zeno.fm/68snnbug8rhvv"),
            s("Radio AMR Kannada", "Kannada · Music", "https://stream.zeno.fm/7g8axtgtsg0uv"),
        },
        {
            s("FM Rainbow Chennai", "101.4 FM · Chennai", "https://d3hrxqn1tritdh.cloudfront.net/b20ff2fc0bb34b3d/b20ff2fc0bb34b3d.m3u8"),
            s("Vividh Bharati Tamil", "100.5 FM · Chennai", "https://d1cvqgmbcpg5yn.cloudfront.net/f893db91dedcb4ab/f893db91dedcb4ab.m3u8"),
            s("FM Gold Chennai", "102.3 FM · Chennai", "https://d1tmej9eu7kw5c.cloudfront.net/84ad819b3f45dc08/84ad819b3f45dc08.m3u8"),
            s("Evergreen Tamil", "Tamil · Classics", "https://stream.zeno.fm/2fhh49f3zf8uv"),
            s("90s Tamil Melodies", "Tamil · Retro", "https://stream.zeno.fm/tqnws2eafwzuv.aac"),
            s("HD Tamil Hits", "Tamil · Latest", "https://stream.zeno.fm/dkxftg6k7tzuv"),
        },
        {
            s("Vividh Bharati", "National · Hindi", "https://d3hrxqn1tritdh.cloudfront.net/146ed6ec6dea5a24/146ed6ec6dea5a24.m3u8"),
            s("Radio Mirchi", "98.3 FM · Delhi", "https://stream.zeno.fm/wgaznsmt92quv"),
            s("FM Gold Delhi", "106.4 FM · Hindi", "https://d3r9rhourdc02u.cloudfront.net/assets/radio/airdelhi03/air003_Auto.m3u8"),
            s("Bollywood Now", "Hindi · New hits", "https://drive.uber.radio/uber/bollywoodnow/icecast.audio"),
            s("Bollywood Gaane Purane", "Hindi · Retro", "https://stream.zeno.fm/6n6ewddtad0uv"),
            s("Bombay Beats", "Hindi · Dance", "https://strmreg.1.fm/bombaybeats_mobile_mp3"),
        },
        {
            s("Capital FM", "London · Pop Hits", "https://media-ssl.musicradio.com/CapitalMP3"),
            s("Pulse 102.7 FM", "Pop / Hip-Hop / EDM Hits", "https://a10.asurahosting.com:7100/radio.mp3"),
            s("Capital Dance", "EDM & Viral Dance", "https://icecast.thisisdax.com/CapitalDanceMP3"),
            s("181.FM Power 181", "Non-Stop Top 40", "https://listen.181fm.com/181-power_128k.mp3"),
            s("Smooth Chill", "Chillout · Ambient", "https://media-ssl.musicradio.com/ChillMP3"),
            s("Radio X UK", "Classic & Indie Rock", "https://media-ssl.musicradio.com/RadioXUKMP3"),
        },
    };

    interface Listener { void onRadioChanged(); }

    private final SharedPreferences prefs;
    private final AudioManager am;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final AudioAttributes attrs = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    private AudioFocusRequest focus;
    private MediaPlayer mp;
    private Listener listener;
    int state = STOPPED;
    int category, stationCat, stationIdx;
    /** True while the radio owns the media card, including after the user stopped it there. */
    boolean onCard;

    RadioPlayer(Context c, Listener l) {
        prefs = c.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        listener = l;
        stationCat = clamp(prefs.getInt("radio_station_cat", 0), CATEGORIES.length);
        stationIdx = clamp(prefs.getInt("radio_station", 0), STATIONS[stationCat].length);
        category = clamp(prefs.getInt("radio_category", stationCat), CATEGORIES.length);
    }

    private static int clamp(int v, int n) { return v < 0 || v >= n ? 0 : v; }

    Station current() { return LauncherPrefs.station(stationCat, stationIdx); }
    boolean active() { return state == BUFFERING || state == LIVE; }

    void setCategory(int c) {
        category = c;
        prefs.edit().putInt("radio_category", c).apply();
        changed();
    }

    void toggle() { if (active()) stop(); else play(stationCat, stationIdx); }

    void step(int d) {
        int n = STATIONS[stationCat].length;
        play(stationCat, (stationIdx + d + n) % n);
    }

    void play(int cat, int idx) {
        releasePlayer();
        stationCat = cat; stationIdx = idx;
        prefs.edit().putInt("radio_station_cat", cat).putInt("radio_station", idx).apply();
        onCard = true;
        if (!requestFocus()) { onCard = false; set(ERROR); return; }
        set(BUFFERING);
        final MediaPlayer p = new MediaPlayer();
        mp = p;
        try {
            p.setAudioAttributes(attrs);
            p.setDataSource(current().url);
            p.setOnPreparedListener(x -> {
                if (mp != x) return;
                h.removeCallbacks(timeout);
                x.start();
                set(LIVE);
            });
            p.setOnInfoListener((x, what, extra) -> {
                if (mp != x) return false;
                if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START && state == LIVE) set(BUFFERING);
                else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END && state == BUFFERING) set(LIVE);
                return false;
            });
            p.setOnErrorListener((x, what, extra) -> { if (mp == x) fail(); return true; });
            p.setOnCompletionListener(x -> { if (mp == x) fail(); });
            p.prepareAsync();
            h.postDelayed(timeout, 20000);
        } catch (Throwable t) {
            fail();
        }
    }

    private final Runnable timeout = () -> { if (state == BUFFERING) fail(); };

    private void fail() {
        releasePlayer();
        abandonFocus();
        onCard = false;
        set(ERROR);
    }

    void stop() {
        releasePlayer();
        abandonFocus();
        set(STOPPED);
    }

    /** Stops and hands the media card back to external players. */
    void yield() {
        onCard = false;
        stop();
    }

    void release() {
        listener = null;
        releasePlayer();
        abandonFocus();
        state = STOPPED;
    }

    private void releasePlayer() {
        h.removeCallbacks(timeout);
        if (mp != null) {
            MediaPlayer p = mp;
            mp = null;
            try { p.reset(); } catch (Throwable ignored) {}
            try { p.release(); } catch (Throwable ignored) {}
        }
    }

    private boolean requestFocus() {
        if (am == null) return true;
        if (focus == null) {
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(this::onFocus, h)
                    .build();
        }
        return am.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonFocus() {
        if (am != null && focus != null) am.abandonAudioFocusRequest(focus);
    }

    private void onFocus(int f) {
        if (f == AudioManager.AUDIOFOCUS_LOSS) yield();
        else if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stop();
        else if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) { if (mp != null) mp.setVolume(0.3f, 0.3f); }
        else if (f == AudioManager.AUDIOFOCUS_GAIN) { if (mp != null) mp.setVolume(1f, 1f); }
    }

    private void set(int s) { state = s; changed(); }
    private void changed() { if (listener != null) listener.onRadioChanged(); }
}
