package io.github.lol6709.deutsch;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/** Огонёк и напоминание: хранится в телефоне, чтобы виджет и уведомления работали без открытого приложения. */
final class Store {
    private Store() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("deutsch", Context.MODE_PRIVATE);
    }

    static String today() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.YEAR) + "-" + (c.get(Calendar.MONTH) + 1) + "-" + c.get(Calendar.DAY_OF_MONTH);
    }

    static String yesterday() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, -1);
        return c.get(Calendar.YEAR) + "-" + (c.get(Calendar.MONTH) + 1) + "-" + c.get(Calendar.DAY_OF_MONTH);
    }

    static void saveDay(Context c, int streak, int done, int goal, boolean met) {
        prefs(c).edit().putInt("streak", streak).putInt("done", done).putInt("goal", goal)
                .putBoolean("met", met).putString("date", today()).apply();
    }

    /** Серия на сегодня с учётом того, что приложение могло не открываться несколько дней. */
    static int streakNow(Context c) {
        SharedPreferences p = prefs(c);
        String d = p.getString("date", "");
        int k = p.getInt("streak", 0);
        if (today().equals(d)) return k;
        if (yesterday().equals(d)) return p.getBoolean("met", false) ? k : 0;
        return 0;
    }

    static int doneToday(Context c) {
        SharedPreferences p = prefs(c);
        return today().equals(p.getString("date", "")) ? p.getInt("done", 0) : 0;
    }

    static boolean metToday(Context c) {
        SharedPreferences p = prefs(c);
        return today().equals(p.getString("date", "")) && p.getBoolean("met", false);
    }

    static int goal(Context c) {
        return Math.max(1, prefs(c).getInt("goal", 20));
    }
}
