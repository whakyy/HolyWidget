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
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
}
