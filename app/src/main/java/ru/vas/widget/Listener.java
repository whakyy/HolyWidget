package ru.vas.widget;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Читает, что сейчас играет в любом плеере, и обновляет виджет */
public class Listener extends NotificationListenerService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<MediaController> watched = new ArrayList<>();
    private TreeMap<Long, String> lyrics = new TreeMap<>();
    private MediaSessionManager sessions;
    private String key = "";
    private Long shown;
    private boolean hadCover;
    private static Listener instance;
    private MediaController active;

    static void control(String action) {
        if (instance == null || instance.active == null) return;
        MediaController.TransportControls t = instance.active.getTransportControls();
        if (action.endsWith("PREV")) t.skipToPrevious();
        else if (action.endsWith("NEXT")) t.skipToNext();
        else if (playing(instance.active)) t.pause();
        else t.play();
    }

    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { refresh(); }
        @Override public void onPlaybackStateChanged(PlaybackState s) { refresh(); }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener onSessions = this::watch;

    private final Runnable tick = this::refresh;

    @Override public void onListenerConnected() {
        instance = this;
        sessions = getSystemService(MediaSessionManager.class);
        ComponentName me = new ComponentName(this, Listener.class);
        sessions.addOnActiveSessionsChangedListener(onSessions, me, handler);
        watch(sessions.getActiveSessions(me));
    }

    @Override public void onListenerDisconnected() {
        if (sessions != null) sessions.removeOnActiveSessionsChangedListener(onSessions);
        watch(null);
        instance = null;
    }

    private void watch(List<MediaController> list) {
        for (MediaController c : watched) c.unregisterCallback(callback);
        watched.clear();
        if (list != null) for (MediaController c : list) {
            c.registerCallback(callback, handler);
            watched.add(c);
        }
        refresh();
    }

    private static boolean playing(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }

    private void refresh() {
        handler.removeCallbacks(tick);
        MediaController player = null;
        for (MediaController c : watched) if (playing(c)) { player = c; break; }
        if (player == null && !watched.isEmpty()) player = watched.get(0);
        active = player;
        MusicWidget.state(this, player == null ? null : player.getPackageName(), player != null && playing(player));
        if (player == null) return;
        MediaMetadata m = player.getMetadata();
        if (m == null) return;
        String title = m.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artist = m.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if (title == null) return;
        if (artist == null) artist = "";
        Bitmap art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);

        String now = title + "\n" + artist;
        if (!now.equals(key)) {
            key = now;
            hadCover = art != null;
            lyrics = new TreeMap<>();
            shown = null;
            MusicWidget.track(this, title, artist, art);
            MusicWidget.lyric(this, "Ищу текст…", "");
            load(now, title, artist, m.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000);
        } else if (!hadCover && art != null) {
            hadCover = true; // обложка часто приходит чуть позже названия
            shown = null;
            MusicWidget.track(this, title, artist, art);
        }

        PlaybackState s = player.getPlaybackState();
        if (s == null) return;
        long position = s.getPosition();
        if (playing(player)) {
            position += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
            handler.postDelayed(tick, 300);
        }
        if (lyrics.isEmpty()) return;
        Map.Entry<Long, String> line = lyrics.floorEntry(position);
        Long at = line == null ? -1L : line.getKey();
        if (!at.equals(shown)) {
            shown = at;
            Map.Entry<Long, String> after = lyrics.higherEntry(at);
            MusicWidget.lyric(this, line == null ? "♪" : line.getValue(), after == null ? "" : after.getValue());
        }
    }

    private void load(String forKey, String title, String artist, long seconds) {
        new Thread(() -> {
            TreeMap<Long, String> found = new TreeMap<>();
            String error = "Текст не найден";
            try {
                URL url = new URL("https://lrclib.net/api/search?track_name=" + Uri.encode(title)
                        + "&artist_name=" + Uri.encode(artist));
                HttpURLConnection http = (HttpURLConnection) url.openConnection();
                http.setRequestProperty("User-Agent", "VasWidget/1.0");
                http.setConnectTimeout(8000);
                http.setReadTimeout(8000);
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                try (InputStream in = http.getInputStream()) {
                    byte[] buf = new byte[8192];
                    for (int n; (n = in.read(buf)) > 0; ) body.write(buf, 0, n);
                }
                JSONArray all = new JSONArray(body.toString("UTF-8"));
                String best = null;
                double bestDiff = Double.MAX_VALUE;
                for (int i = 0; i < all.length(); i++) {
                    JSONObject o = all.getJSONObject(i);
                    if (o.isNull("syncedLyrics")) continue;
                    double diff = seconds > 0 ? Math.abs(o.optDouble("duration", 0) - seconds) : 0;
                    if (diff < bestDiff) { bestDiff = diff; best = o.getString("syncedLyrics"); }
                }
                if (best != null) {
                    Pattern p = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\](.*)");
                    for (String row : best.split("\n")) {
                        Matcher x = p.matcher(row);
                        if (!x.matches()) continue;
                        long ms = Long.parseLong(x.group(1)) * 60000 + (long) (Double.parseDouble(x.group(2)) * 1000);
                        String text = x.group(3).trim();
                        found.put(ms, text.isEmpty() ? "♪" : text);
                    }
                }
            } catch (Exception e) {
                error = "Нет связи с сервисом текстов";
            }
            String message = error;
            handler.post(() -> {
                if (!forKey.equals(key)) return; // трек уже сменился
                lyrics = found;
                shown = null;
                if (found.isEmpty()) MusicWidget.lyric(this, message, "");
                refresh();
            });
        }).start();
    }
}
