package io.github.lol6709.deutsch;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.util.Calendar;

/** Виджет на главный экран: огонёк, серия дней, прогресс за сегодня и дата по-немецки. */
public class StreakWidget extends AppWidgetProvider {

    private static final String[] WD = {"Sonntag", "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag"};
    private static final String[] MON = {"Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"};

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, views(c));
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, StreakWidget.class));
        if (ids.length > 0) m.updateAppWidget(ids, views(c));
    }

    static String days(int n) {
        int a = n % 10, b = n % 100;
        if (a == 1 && b != 11) return "день подряд";
        if (a >= 2 && a <= 4 && (b < 10 || b >= 20)) return "дня подряд";
        return "дней подряд";
    }

    private static RemoteViews views(Context c) {
        int k = Store.streakNow(c), done = Store.doneToday(c), goal = Store.goal(c);
        boolean met = Store.metToday(c);
        Calendar cal = Calendar.getInstance();
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_streak);
        v.setTextViewText(R.id.w_num, String.valueOf(k));
        v.setTextViewText(R.id.w_label, k > 0 ? days(k) : "зажги огонёк сегодня");
        v.setTextViewText(R.id.w_today, "сегодня " + done + " из " + goal + (met ? " ✓" : ""));
        v.setTextViewText(R.id.w_date, WD[cal.get(Calendar.DAY_OF_WEEK) - 1] + ", " + cal.get(Calendar.DAY_OF_MONTH) + ". " + MON[cal.get(Calendar.MONTH)]);
        v.setProgressBar(R.id.w_bar, 100, Math.min(100, done * 100 / goal), false);
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 1, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }
}
