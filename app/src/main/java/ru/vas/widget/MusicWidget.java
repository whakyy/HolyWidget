package ru.vas.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.RemoteViews;

public class MusicWidget extends AppWidgetProvider {
    private static String title = "Включи музыку", artist = "", line = "", next = "";
    private static Bitmap cover;
    private static int page;
    private static String app = "";
    private static boolean live, playing;

    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (a != null && a.startsWith("ru.vas.widget.")) Listener.control(a);
        else super.onReceive(c, i);
    }

    /** Какой плеер сейчас активен и играет ли он */
    static void state(Context c, String pkg, boolean isPlaying) {
        boolean has = pkg != null;
        if (has == live && isPlaying == playing && (!has || pkg.equals(app))) return;
        live = has; playing = isPlaying;
        if (has) {
            app = pkg;
            c.getSharedPreferences("w", Context.MODE_PRIVATE).edit().putString("player", pkg).apply();
        }
        AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c, MusicWidget.class), full(c));
    }

    private static PendingIntent open(Context c) {
        if (app.isEmpty()) app = c.getSharedPreferences("w", Context.MODE_PRIVATE).getString("player", "");
        Intent i = c.getPackageManager().getLaunchIntentForPackage(app);
        if (i == null) i = new Intent(c, MainActivity.class);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static PendingIntent press(Context c, String action) {
        Intent i = new Intent(c, MusicWidget.class).setAction("ru.vas.widget." + action);
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_IMMUTABLE);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        m.updateAppWidget(ids, full(c));
    }

    static void track(Context c, String t, String a, Bitmap art) {
        title = t; artist = a; line = ""; next = "";
        cover = art == null ? null : Bitmap.createScaledBitmap(art, 200, 200, true);
        AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c, MusicWidget.class), full(c));
    }

    static void lyric(Context c, String current, String upcoming) {
        line = current; next = upcoming; page ^= 1;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.music_widget);
        lines(v);
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        m.partiallyUpdateAppWidget(m.getAppWidgetIds(new ComponentName(c, MusicWidget.class)), v);
    }

    private static void lines(RemoteViews v) {
        v.setTextViewText(page == 0 ? R.id.line0 : R.id.line1, line);
        v.setInt(R.id.flip, "setDisplayedChild", page);
        v.setTextViewText(R.id.next, next);
    }

    private static RemoteViews full(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.music_widget);
        v.setTextViewText(R.id.title, title);
        v.setTextViewText(R.id.artist, artist);
        if (cover != null) v.setImageViewBitmap(R.id.cover, cover);
        else v.setImageViewResource(R.id.cover, android.R.drawable.ic_media_play);
        lines(v);
        v.setOnClickPendingIntent(R.id.root, open(c));
        v.setImageViewResource(R.id.btn_play, playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
        v.setOnClickPendingIntent(R.id.btn_prev, press(c, "PREV"));
        // если плеер закрыт, кнопка пуска открывает его
        v.setOnClickPendingIntent(R.id.btn_play, live ? press(c, "PLAY") : open(c));
        v.setOnClickPendingIntent(R.id.btn_next, press(c, "NEXT"));
        return v;
    }
}
