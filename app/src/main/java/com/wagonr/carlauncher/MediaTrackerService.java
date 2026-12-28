package com.wagonr.carlauncher;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import java.util.List;

/**
 * Notification listener: reads the active media session (title / artist / art / progress)
 * and the ongoing navigation notification of Google Maps, Organic Maps or Waze.
 * Does nothing until the user grants Notification Access.
 */
public class MediaTrackerService extends NotificationListenerService {
    public interface Listener {
        void onMediaChanged(String title, String artist, String album, String app, boolean playing, boolean hasSession, Bitmap art);
        void onNavChanged(String title, String text, String sub, String pkg, boolean active);
    }

    static final String[] NAV_APPS = {
            "com.google.android.apps.maps", "app.organicmaps", "app.organicmaps.web", "com.waze"
    };

    private static MediaTrackerService instance;
    private static Listener listener;
    private static String lastTitle = "", lastArtist = "", lastAlbum = "", lastApp = "";
    private static boolean lastPlaying = false, lastHas = false;
    private static Bitmap lastArt = null;
    private static String navTitle = "", navText = "", navSub = "", navPkg = "";
    private static boolean navActive = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaSessionManager msm;
    private MediaController active;
    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChanged =
            new MediaSessionManager.OnActiveSessionsChangedListener() {
                @Override public void onActiveSessionsChanged(List<MediaController> controllers) {
                    pick(controllers);
                }
            };
    private final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata metadata) { publish(); }
        @Override public void onPlaybackStateChanged(PlaybackState state) { publish(); }
        @Override public void onSessionDestroyed() { refresh(); }
    };

    public static void setListener(Listener l) {
        listener = l;
        if (l != null) {
            l.onMediaChanged(lastTitle, lastArtist, lastAlbum, lastApp, lastPlaying, lastHas, lastArt);
            l.onNavChanged(navTitle, navText, navSub, navPkg, navActive);
        }
    }

    public static boolean isEnabled(Context ctx) {
        String flat = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        if (TextUtils.isEmpty(flat)) return false;
        String me = new ComponentName(ctx, MediaTrackerService.class).flattenToString();
        String meShort = new ComponentName(ctx, MediaTrackerService.class).flattenToShortString();
        for (String s : flat.split(":")) {
            if (me.equals(s) || meShort.equals(s)) return true;
        }
        return false;
    }

    /** Sends a transport command to the active session. Returns false if no session is available. */
    public static boolean transport(int keyCode) {
        MediaController c = instance != null ? instance.active : null;
        if (c == null) return false;
        try {
            MediaController.TransportControls tc = c.getTransportControls();
            switch (keyCode) {
                case android.view.KeyEvent.KEYCODE_MEDIA_NEXT: tc.skipToNext(); return true;
                case android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS: tc.skipToPrevious(); return true;
                case android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                    PlaybackState st = c.getPlaybackState();
                    if (st != null && st.getState() == PlaybackState.STATE_PLAYING) tc.pause();
                    else tc.play();
                    return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    /** Seeks the active session to the given position, if the player allows seeking. */
    public static boolean seekTo(long ms) {
        MediaController c = instance != null ? instance.active : null;
        if (c == null) return false;
        try {
            PlaybackState st = c.getPlaybackState();
            if (st != null && (st.getActions() & PlaybackState.ACTION_SEEK_TO) == 0) return false;
            c.getTransportControls().seekTo(ms);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** {position ms, duration ms} of the active session, extrapolated while playing. duration 0 = unknown. */
    public static long[] progress() {
        MediaController c = instance != null ? instance.active : null;
        if (c == null) return new long[]{-1, 0};
        try {
            long dur = 0;
            MediaMetadata md = c.getMetadata();
            if (md != null) dur = md.getLong(MediaMetadata.METADATA_KEY_DURATION);
            PlaybackState st = c.getPlaybackState();
            if (st == null) return new long[]{-1, dur};
            long pos = st.getPosition();
            if (st.getState() == PlaybackState.STATE_PLAYING && st.getLastPositionUpdateTime() > 0) {
                long dt = SystemClock.elapsedRealtime() - st.getLastPositionUpdateTime();
                if (dt > 0 && dt < 3600_000L) pos += (long) (dt * st.getPlaybackSpeed());
            }
            if (dur > 0 && pos > dur) pos = dur;
            if (pos < 0) pos = 0;
            return new long[]{pos, dur};
        } catch (Throwable t) {
            return new long[]{-1, 0};
        }
    }

    /** Next queue item title, or null when the player publishes no queue. */
    public static String nextInQueue() {
        MediaController c = instance != null ? instance.active : null;
        if (c == null) return null;
        try {
            List<MediaSession.QueueItem> q = c.getQueue();
            PlaybackState st = c.getPlaybackState();
            if (q == null || q.size() < 2 || st == null) return null;
            long id = st.getActiveQueueItemId();
            for (int i = 0; i < q.size(); i++) {
                if (q.get(i).getQueueId() == id && i + 1 < q.size()) {
                    CharSequence t = q.get(i + 1).getDescription().getTitle();
                    return t == null ? null : t.toString();
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** Opens the active player app. */
    public static String activeApp() {
        MediaController c = instance != null ? instance.active : null;
        return c == null ? null : c.getPackageName();
    }

    @Override public void onListenerConnected() {
        instance = this;
        try {
            msm = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName cn = new ComponentName(this, MediaTrackerService.class);
            msm.addOnActiveSessionsChangedListener(sessionsChanged, cn, handler);
            pick(msm.getActiveSessions(cn));
        } catch (Throwable t) {
            // media info simply stays unavailable
        }
        scanNav();
    }

    @Override public void onListenerDisconnected() { cleanup(); }

    @Override public void onDestroy() {
        cleanup();
        super.onDestroy();
    }

    private void cleanup() {
        try { if (msm != null) msm.removeOnActiveSessionsChangedListener(sessionsChanged); } catch (Throwable ignored) {}
        if (active != null) { try { active.unregisterCallback(cb); } catch (Throwable ignored) {} }
        active = null;
        if (instance == this) instance = null;
        lastHas = false;
        navActive = false;
        notifyListener();
        notifyNav();
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (active == null) refresh();
        else publish();
        scanNav();
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        refresh();
        scanNav();
    }

    private void refresh() {
        try {
            if (msm != null) pick(msm.getActiveSessions(new ComponentName(this, MediaTrackerService.class)));
        } catch (Throwable ignored) {}
    }

    private static boolean isNavApp(String pkg) {
        for (String s : NAV_APPS) if (s.equals(pkg)) return true;
        return false;
    }

    private void pick(List<MediaController> controllers) {
        MediaController chosen = null;
        if (controllers != null) {
            for (MediaController c : controllers) {
                if (isNavApp(c.getPackageName())) continue;
                PlaybackState st = c.getPlaybackState();
                boolean playing = st != null && st.getState() == PlaybackState.STATE_PLAYING;
                if (chosen == null || playing) chosen = c;
                if (playing) break;
            }
        }
        if (active != null && (chosen == null || !active.getSessionToken().equals(chosen.getSessionToken()))) {
            try { active.unregisterCallback(cb); } catch (Throwable ignored) {}
            active = null;
        }
        if (chosen != null && active == null) {
            active = chosen;
            try { active.registerCallback(cb, handler); } catch (Throwable ignored) {}
        }
        publish();
    }

    private void publish() {
        String title = "", artist = "", album = "", app = "";
        boolean playing = false, has = false;
        Bitmap art = null;
        if (active != null) {
            has = true;
            app = active.getPackageName();
            try {
                MediaMetadata md = active.getMetadata();
                if (md != null) {
                    CharSequence t = md.getText(MediaMetadata.METADATA_KEY_TITLE);
                    if (t == null) t = md.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
                    CharSequence a = md.getText(MediaMetadata.METADATA_KEY_ARTIST);
                    if (a == null) a = md.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
                    CharSequence al = md.getText(MediaMetadata.METADATA_KEY_ALBUM);
                    if (t != null) title = t.toString();
                    if (a != null) artist = a.toString();
                    if (al != null) album = al.toString();
                    art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                    if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
                    if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                }
                PlaybackState st = active.getPlaybackState();
                playing = st != null && st.getState() == PlaybackState.STATE_PLAYING;
            } catch (Throwable ignored) {}
            if (art == null) art = artFromNotification(app);
        }
        if (art != null) art = shrink(art);
        lastTitle = title; lastArtist = artist; lastAlbum = album; lastApp = app; lastPlaying = playing; lastHas = has; lastArt = art;
        notifyListener();
    }

    private Bitmap artFromNotification(String pkg) {
        try {
            StatusBarNotification[] all = getActiveNotifications();
            if (all == null) return null;
            for (StatusBarNotification sbn : all) {
                if (!sbn.getPackageName().equals(pkg)) continue;
                Notification n = sbn.getNotification();
                if (n == null) continue;
                Bundle ex = n.extras;
                if (ex != null) {
                    Object pic = ex.get(Notification.EXTRA_PICTURE);
                    if (pic instanceof Bitmap) return (Bitmap) pic;
                }
                Icon li = n.getLargeIcon();
                if (li != null) {
                    android.graphics.drawable.Drawable d = li.loadDrawable(this);
                    if (d instanceof android.graphics.drawable.BitmapDrawable) {
                        return ((android.graphics.drawable.BitmapDrawable) d).getBitmap();
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Bitmap shrink(Bitmap b) {
        try {
            int m = Math.max(b.getWidth(), b.getHeight());
            if (m <= 384) return b;
            float s = 384f / m;
            return Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * s)), Math.max(1, Math.round(b.getHeight() * s)), true);
        } catch (Throwable t) {
            return b;
        }
    }

    private static String cs(CharSequence c) { return c == null ? "" : c.toString().trim(); }

    private void scanNav() {
        String title = "", text = "", sub = "", pkg = "";
        boolean found = false;
        try {
            StatusBarNotification[] all = getActiveNotifications();
            if (all != null) outer:
            for (String navApp : NAV_APPS) {
                for (StatusBarNotification sbn : all) {
                    if (!navApp.equals(sbn.getPackageName())) continue;
                    Notification n = sbn.getNotification();
                    if (n == null || n.extras == null) continue;
                    boolean ongoing = (n.flags & Notification.FLAG_ONGOING_EVENT) != 0;
                    boolean navCat = Notification.CATEGORY_NAVIGATION.equals(n.category);
                    if (!ongoing && !navCat) continue;
                    String t = cs(n.extras.getCharSequence(Notification.EXTRA_TITLE));
                    String x = cs(n.extras.getCharSequence(Notification.EXTRA_TEXT));
                    if (x.isEmpty()) x = cs(n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT));
                    String s = cs(n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT));
                    if (t.isEmpty() && x.isEmpty()) continue;
                    if (!navCat) {
                        String ch = n.getChannelId() == null ? "" : n.getChannelId().toLowerCase(java.util.Locale.US);
                        String all2 = (t + " " + x).toLowerCase(java.util.Locale.US);
                        boolean progress = n.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0
                                || n.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
                                || Notification.CATEGORY_PROGRESS.equals(n.category);
                        if (progress || ch.contains("download") || ch.contains("update") || all2.contains("download")) continue;
                    }
                    title = t; text = x; sub = s; pkg = navApp;
                    found = true;
                    break outer;
                }
            }
        } catch (Throwable ignored) {}
        navTitle = title; navText = text; navSub = sub; navPkg = pkg; navActive = found;
        notifyNav();
    }

    private static void notifyListener() {
        final Listener l = listener;
        if (l != null) new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { l.onMediaChanged(lastTitle, lastArtist, lastAlbum, lastApp, lastPlaying, lastHas, lastArt); }
        });
    }

    private static void notifyNav() {
        final Listener l = listener;
        if (l != null) new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { l.onNavChanged(navTitle, navText, navSub, navPkg, navActive); }
        });
    }
}
