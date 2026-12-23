package com.manik.deutschflash;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import java.util.Calendar;

final class Reminders {
    static final int REMINDER = 1, STREAK = 2;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("df_native", Context.MODE_PRIVATE); }

    static void scheduleAll(Context c) {
        SharedPreferences p = prefs(c);
        schedule(c, REMINDER, p.getInt("rem_mask", 0) != 0, p.getInt("rem_h", 8), p.getInt("rem_m", 0));
        schedule(c, STREAK, p.getBoolean("str_on", false), p.getInt("str_h", 21), p.getInt("str_m", 0));
    }

    private static void schedule(Context c, int id, boolean on, int h, int m) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, id, new Intent(c, ReminderReceiver.class).putExtra("id", id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (!on) return;
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, h);
        t.set(Calendar.MINUTE, m);
        t.set(Calendar.SECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis() + 1000) t.add(Calendar.DAY_OF_MONTH, 1);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), pi);
    }

    static boolean show(Context c, int id, String body) {
        NotificationManagerCompat nm = NotificationManagerCompat.from(c);
        if (!nm.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= 26) {
            c.getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel("df", "DeutschFlash", NotificationManager.IMPORTANCE_DEFAULT));
        }
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        try {
            nm.notify(id, new NotificationCompat.Builder(c, "df").setSmallIcon(c.getApplicationInfo().icon)
                    .setContentTitle("DeutschFlash 🇩🇪").setContentText(body).setContentIntent(open).setAutoCancel(true).build());
            return true;
        } catch (SecurityException e) { return false; }
    }
}
