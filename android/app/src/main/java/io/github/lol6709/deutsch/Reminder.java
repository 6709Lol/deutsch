package io.github.lol6709.deutsch;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;

/** Напоминание позаниматься в выбранное время. Срабатывает каждый день, если цель ещё не выполнена. */
public class Reminder extends BroadcastReceiver {

    static final String CHANNEL = "remind";

    static void set(Context c, boolean on, int h, int m) {
        Store.prefs(c).edit().putBoolean("remOn", on).putInt("remH", h).putInt("remM", m).apply();
        schedule(c);
    }

    static void schedule(Context c) {
        SharedPreferences p = Store.prefs(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 2, new Intent(c, Reminder.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        if (!p.getBoolean("remOn", false)) return;
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, p.getInt("remH", 18));
        t.set(Calendar.MINUTE, p.getInt("remM", 0));
        t.set(Calendar.SECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_MONTH, 1);
        am.setRepeating(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
    }

    static void channel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, c.getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT));
        }
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        StreakWidget.refreshAll(c);
        if (Store.metToday(c)) return; // цель уже выполнена — не беспокоим
        channel(c);
        int k = Store.streakNow(c);
        String text = k > 0
                ? "Не потеряй огонёк 🔥 " + k + " " + StreakWidget.days(k) + ". Пара минут — и серия продолжится!"
                : "Пять минут немецкого — и огонёк 🔥 загорится!";
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(c, 3, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("Zeit für Deutsch!")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true);
        try {
            c.getSystemService(NotificationManager.class).notify(1, b.build());
        } catch (SecurityException ignored) {
            // нет разрешения на уведомления
        }
    }

    /** После перезагрузки телефона будильник нужно поставить заново. */
    public static class Boot extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            schedule(c);
            StreakWidget.refreshAll(c);
        }
    }
}
