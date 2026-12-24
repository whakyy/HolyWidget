package ru.vas.widget;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad * 3, pad, pad);

        Button access = new Button(this);
        access.setText("Дать доступ к музыке");
        access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        box.addView(access);

        TextView help = new TextView(this);
        help.setText("Расписание: сначала день (Пн, Вт…), под ним уроки вида 8:30-9:15 Математика");
        help.setPadding(0, pad, 0, pad / 2);
        box.addView(help);

        EditText text = new EditText(this);
        text.setText(LessonWidget.schedule(this));
        text.setMinLines(12);
        text.setGravity(Gravity.TOP);
        box.addView(text);

        Button save = new Button(this);
        save.setText("Сохранить расписание");
        save.setOnClickListener(v -> {
            getSharedPreferences("w", MODE_PRIVATE).edit().putString("lessons", text.getText().toString()).apply();
            LessonWidget.refresh(this);
            Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show();
        });
        box.addView(save);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }
}
