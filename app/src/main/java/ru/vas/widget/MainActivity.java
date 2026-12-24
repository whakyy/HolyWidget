package ru.vas.widget;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final String[] NAMES = {"Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб"};
    private static final int[] ORDER = {1, 2, 3, 4, 5, 6, 0};

    /** Уроки по дням: {начало в минутах, конец в минутах, название} */
    private final List<List<Object[]>> week = new ArrayList<>();
    private final Button[] tabs = new Button[7];
    private LinearLayout rows;
    private int day;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        for (int d = 0; d < 7; d++) week.add(LessonWidget.today(LessonWidget.schedule(this), d));
        day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) - 1;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(48), dp(12), dp(24));

        Button access = button("Дать доступ к музыке");
        access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        box.addView(access);

        TextView head = new TextView(this);
        head.setText("Расписание уроков");
        head.setTextSize(20);
        head.setPadding(0, dp(16), 0, dp(8));
        box.addView(head);

        LinearLayout days = new LinearLayout(this);
        for (int d : ORDER) {
            tabs[d] = button(NAMES[d]);
            tabs[d].setOnClickListener(v -> { day = d; show(); });
            days.addView(tabs[d], new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        box.addView(days);

        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        box.addView(rows);

        Button add = button("+ Добавить урок");
        add.setOnClickListener(v -> {
            List<Object[]> list = week.get(day);
            int start = list.isEmpty() ? 8 * 60 + 30 : (Integer) list.get(list.size() - 1)[1] + 10;
            start = Math.min(start, 23 * 60);
            Object[] lesson = {start, Math.min(start + 45, 23 * 60 + 59), ""};
            list.add(lesson);
            addRow(lesson);
        });
        box.addView(add);

        Button save = button("Сохранить");
        save.setOnClickListener(v -> {
            save();
            Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show();
        });
        box.addView(save);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
        show();
    }

    @Override protected void onPause() {
        super.onPause();
        save();
    }

    private void show() {
        for (int d = 0; d < 7; d++) tabs[d].setAlpha(d == day ? 1f : 0.4f);
        rows.removeAllViews();
        for (Object[] lesson : week.get(day)) addRow(lesson);
    }

    private void addRow(Object[] lesson) {
        LinearLayout row = new LinearLayout(this);

        EditText name = new EditText(this);
        name.setHint("Урок");
        name.setSingleLine(true);
        name.setText((String) lesson[2]);
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { lesson[2] = s.toString(); }
        });
        row.addView(name, new LinearLayout.LayoutParams(0, dp(52), 1));

        Button from = button(clock((Integer) lesson[0]));
        Button to = button(clock((Integer) lesson[1]));
        from.setOnClickListener(v -> pick((Integer) lesson[0], time -> {
            int length = (Integer) lesson[1] - (Integer) lesson[0];
            lesson[0] = time;
            lesson[1] = Math.min(time + length, 23 * 60 + 59);
            from.setText(clock(time));
            to.setText(clock((Integer) lesson[1]));
        }));
        to.setOnClickListener(v -> pick((Integer) lesson[1], time -> {
            if (time <= (Integer) lesson[0]) {
                Toast.makeText(this, "Конец должен быть позже начала", Toast.LENGTH_SHORT).show();
                return;
            }
            lesson[1] = time;
            to.setText(clock(time));
        }));
        Button delete = button("✕");
        delete.setContentDescription("Удалить урок");
        delete.setOnClickListener(v -> {
            week.get(day).remove(lesson);
            rows.removeView(row);
        });
        row.addView(from, new LinearLayout.LayoutParams(dp(66), dp(52)));
        row.addView(to, new LinearLayout.LayoutParams(dp(66), dp(52)));
        row.addView(delete, new LinearLayout.LayoutParams(dp(40), dp(52)));
        rows.addView(row);
    }

    private interface Picked { void set(int minutes); }

    private void pick(int current, Picked done) {
        new TimePickerDialog(this, (v, h, m) -> done.set(h * 60 + m), current / 60, current % 60, true).show();
    }

    private void save() {
        StringBuilder out = new StringBuilder();
        for (int d : ORDER) {
            out.append(NAMES[d]).append('\n');
            for (Object[] l : week.get(d)) {
                String name = ((String) l[2]).trim();
                out.append(clock((Integer) l[0])).append('-').append(clock((Integer) l[1])).append(' ')
                        .append(name.isEmpty() ? "Урок" : name).append('\n');
            }
        }
        getSharedPreferences("w", MODE_PRIVATE).edit().putString("lessons", out.toString()).apply();
        LessonWidget.refresh(this);
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        return b;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private static String clock(int minutes) {
        return minutes / 60 + ":" + (minutes % 60 < 10 ? "0" : "") + minutes % 60;
    }
}
