package com.manik.deutschflash;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        int id = intent.getIntExtra("id", Reminders.REMINDER);
        Calendar now = Calendar.getInstance();
        if (id == Reminders.REMINDER) {
            // the web app sends a bit mask where bit 0 = Sunday
            int bit = 1 << (now.get(Calendar.DAY_OF_WEEK) - 1);
            if ((Reminders.prefs(c).getInt("rem_mask", 0) & bit) != 0) Reminders.show(c, id, "আজকের German practice বাকি! ⚡");
        } else {
            String today = now.get(Calendar.YEAR) + "-" + (now.get(Calendar.MONTH) + 1) + "-" + now.get(Calendar.DAY_OF_MONTH);
            if (!today.equals(Reminders.prefs(c).getString("last", ""))) Reminders.show(c, id, "🔥 আজ এখনো practice হয়নি, streak বাঁচাও!");
        }
        Reminders.scheduleAll(c);
    }
}
