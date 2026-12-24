package ru.vas.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LessonWidget extends AppWidgetProvider {
    static final String EXAMPLE = "Пн\n8:30-9:15 Математика\n9:25-10:10 Русский язык\n10:30-11:15 Физика\n"
            + "Вт\n8:30-9:15 История\n9:25-10:10 Английский";
    private static final String[][] DAYS = {{"вс", "воскресенье"}, {"пн", "понедельник"}, {"вт", "вторник"},
            {"ср", "среда"}, {"чт", "четверг"}, {"пт", "пятница"}, {"сб", "суббота"}};

    static String schedule(Context c) {
        return c.getSharedPreferences("w", Context.MODE_PRIVATE).getString("lessons", EXAMPLE);
    }

    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, LessonWidget.class));
        if (ids.length > 0) draw(c, m, ids);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { draw(c, m, ids); }

    @Override public void onReceive(Context c, Intent i) {
        if ("ru.vas.widget.TICK".equals(i.getAction())) refresh(c);
        else super.onReceive(c, i);
    }

    /** Уроки на сегодня: {начало в минутах, конец в минутах, название} */
    static List<Object[]> today(String text, int day) {
        Pattern p = Pattern.compile("(\\d{1,2})[:.](\\d\\d)\\s*[-–—]\\s*(\\d{1,2})[:.](\\d\\d)\\s+(.+)");
        List<Object[]> out = new ArrayList<>();
        int current = -1;
        for (String raw : text.split("\n")) {
            String row = raw.trim();
            Matcher x = p.matcher(row);
            if (x.matches()) {
                if (current == day) out.add(new Object[]{
                        Integer.parseInt(x.group(1)) * 60 + Integer.parseInt(x.group(2)),
                        Integer.parseInt(x.group(3)) * 60 + Integer.parseInt(x.group(4)), x.group(5)});
                continue;
            }
            String word = row.toLowerCase().replace(":", "");
            for (int d = 0; d < DAYS.length; d++)
                if (word.equals(DAYS[d][0]) || word.equals(DAYS[d][1])) current = d;
        }
        out.sort((a, b) -> (Integer) a[0] - (Integer) b[0]);
        return out;
    }

    private static String clock(int minutes) {
        return minutes / 60 + ":" + (minutes % 60 < 10 ? "0" : "") + minutes % 60;
    }

    private static void draw(Context c, AppWidgetManager m, int[] ids) {
        Calendar now = Calendar.getInstance();
        List<Object[]> lessons = today(schedule(c), now.get(Calendar.DAY_OF_WEEK) - 1);
        int minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        String status = lessons.isEmpty() ? "Сегодня" : "На сегодня всё";
        String name = lessons.isEmpty() ? "Уроков нет 🎉" : "Уроки закончились 🎉";
        String after = "";
        int target = -1;
        for (int i = 0; i < lessons.size(); i++) {
            int start = (Integer) lessons.get(i)[0], end = (Integer) lessons.get(i)[1];
            if (minute >= end) continue;
            name = (String) lessons.get(i)[2];
            if (minute >= start) {
                status = "До конца урока";
                target = end;
                after = i + 1 < lessons.size() ? "Дальше: " + lessons.get(i + 1)[2] : "Это последний урок";
            } else {
                status = i == 0 ? "До начала уроков" : "Перемена, до урока";
                target = start;
                after = "Начало в " + clock(start);
            }
            break;
        }

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.lesson_widget);
        v.setTextViewText(R.id.status, status);
        v.setTextViewText(R.id.lesson, name);
        v.setTextViewText(R.id.after, after);

        // следующее обновление: конец урока/перемены или полночь
        Calendar at = (Calendar) now.clone();
        at.set(Calendar.SECOND, 0);
        at.set(Calendar.MILLISECOND, 0);
        at.set(Calendar.HOUR_OF_DAY, 0);
        at.set(Calendar.MINUTE, 0);
        if (target >= 0) at.add(Calendar.MINUTE, target);
        else at.add(Calendar.DAY_OF_MONTH, 1);

        if (target >= 0) {
            long base = SystemClock.elapsedRealtime() + at.getTimeInMillis() - System.currentTimeMillis();
            v.setViewVisibility(R.id.left, View.VISIBLE);
            v.setChronometerCountDown(R.id.left, true);
            v.setChronometer(R.id.left, base, null, true);
        } else {
            v.setViewVisibility(R.id.left, View.GONE);
        }
        v.setOnClickPendingIntent(R.id.lesson_root, PendingIntent.getActivity(c, 1,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(ids, v);

        PendingIntent tick = PendingIntent.getBroadcast(c, 0,
                new Intent(c, LessonWidget.class).setAction("ru.vas.widget.TICK"), PendingIntent.FLAG_IMMUTABLE);
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        try {
            alarms.setExact(AlarmManager.RTC, at.getTimeInMillis() + 500, tick);
        } catch (SecurityException e) {
            alarms.set(AlarmManager.RTC, at.getTimeInMillis() + 500, tick);
        }
    }
}
