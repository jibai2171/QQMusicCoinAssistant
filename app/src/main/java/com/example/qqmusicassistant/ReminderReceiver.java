package com.example.qqmusicassistant;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Local daily reminder. It never interacts with QQ Music or submits tasks. */
public class ReminderReceiver extends BroadcastReceiver {
    private static final String PREF = "coin_assistant";
    private static final String CHANNEL = "daily_task_reminder";
    private static final int REQUEST_CODE = 1707;

    @Override public void onReceive(Context context, Intent intent) {
        if (intent != null && "com.example.qqmusicassistant.DAILY_REMINDER".equals(intent.getAction())) {
            if (context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean("daily_reminder_enabled", false)) {
                int remaining = remainingTasks(context);
                if (remaining > 0) showNotification(context, remaining);
                scheduleNext(context);
            }
        }
    }

    static void scheduleNext(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        android.content.SharedPreferences prefs =
                context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, prefs.getInt("reminder_hour", 10));
        next.set(Calendar.MINUTE, prefs.getInt("reminder_minute", 0));
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (!next.after(Calendar.getInstance())) next.add(Calendar.DAY_OF_YEAR, 1);
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction("com.example.qqmusicassistant.DAILY_REMINDER");
        PendingIntent pending = PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pending);
    }

    static void cancel(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction("com.example.qqmusicassistant.DAILY_REMINDER");
        PendingIntent pending = PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (manager != null) manager.cancel(pending);
        pending.cancel();
    }

    private int remainingTasks(Context context) {
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        String[] keys = {"task_" + date + "_0", "task_" + date + "_1", "task_" + date + "_2", "task_" + date + "_3"};
        android.content.SharedPreferences prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        int remaining = 0;
        for (String key : keys) if (!prefs.getBoolean(key, false)) remaining++;
        return remaining;
    }

    private void showNotification(Context context, int remaining) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "每日任务提醒", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("提醒检查尚未完成的金币任务");
            manager.createNotificationChannel(channel);
        }
        Intent open = new Intent(context, MainActivity.class);
        PendingIntent content = PendingIntent.getActivity(context, 1708, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL) : new Notification.Builder(context);
        Notification notification = builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("QQ音乐任务检查提醒")
                .setContentText("今天还有 " + remaining + " 项任务未标记完成，记得查看任务进度。")
                .setContentIntent(content).setAutoCancel(true).build();
        try { manager.notify(1707, notification); } catch (SecurityException ignored) { }
    }
}
