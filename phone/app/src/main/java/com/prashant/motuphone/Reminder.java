package com.prashant.motuphone;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import java.util.Calendar;
import org.json.JSONObject;

/** Reminders and timers. The phone's own alarm clock wakes them, so they ring with Motu closed and after a restart. */
public class Reminder extends BroadcastReceiver {
    static SharedPreferences store(Context c) { return c.getSharedPreferences("reminders", Context.MODE_PRIVATE); }
    private static PendingIntent fire(Context c, String id) { return PendingIntent.getBroadcast(c, id.hashCode(), new Intent(c, Reminder.class).setAction("ring").putExtra("id", id), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); }

    /** every: "" once, "day", "week", or "weekday" */
    static void set(Context c, String id, long at, String title, String every, boolean timer) {
        try { store(c).edit().putString(id, new JSONObject().put("at", at).put("t", title).put("e", every).put("k", timer).toString()).apply(); } catch (Exception e) { return; }
        arm(c, id, at);
    }
    private static void arm(Context c, String id, long at) {
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE); PendingIntent p = fire(c, id);
        try { m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p); } catch (SecurityException e) { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p); }
    }
    static void cancel(Context c, String id) {
        store(c).edit().remove(id).apply(); ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(fire(c, id)); ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(id.hashCode());
    }
    static long next(long at, String every, long now) {
        Calendar k = Calendar.getInstance(); k.setTimeInMillis(at); int step = every.equals("week") ? 7 : 1;
        do { k.add(Calendar.DAY_OF_YEAR, step); } while (k.getTimeInMillis() <= now || (every.equals("weekday") && (k.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY || k.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY)));
        return k.getTimeInMillis();
    }
    /** after a restart every waiting alarm is gone, so set them all again; ones missed while off ring now */
    static void rearm(Context c) {
        for (java.util.Map.Entry<String, ?> e : store(c).getAll().entrySet()) { try { JSONObject o = new JSONObject((String) e.getValue()); if (!o.has("rang")) { arm(c, e.getKey(), Math.max(System.currentTimeMillis() + 3000, o.getLong("at"))); } } catch (Exception x) { /* a damaged entry must not stop the others */ } }
    }
    private static String channel(Context c, boolean timer) {
        String id = timer ? "timer" : "remind"; NotificationChannel h = new NotificationChannel(id, timer ? "Timers" : "Reminders", NotificationManager.IMPORTANCE_HIGH); h.enableVibration(true); h.setVibrationPattern(new long[]{0, 400, 200, 400, 200, 400});
        h.setSound(RingtoneManager.getDefaultUri(timer ? RingtoneManager.TYPE_ALARM : RingtoneManager.TYPE_NOTIFICATION), new AudioAttributes.Builder().setUsage(timer ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION_EVENT).build());
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(h); return id;
    }
    private static Notification.Action act(Context c, String id, String what, String label) {
        PendingIntent p = PendingIntent.getBroadcast(c, (id + what).hashCode(), new Intent(c, Reminder.class).setAction(what).putExtra("id", id), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); return new Notification.Action.Builder(null, label, p).build();
    }

    @Override public void onReceive(Context c, Intent in) {
        String id = in.getStringExtra("id"), s = id == null ? null : store(c).getString(id, null); if (s == null) { return; }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        try {
            JSONObject o = new JSONObject(s); String every = o.optString("e"); boolean timer = o.optBoolean("k"); long now = System.currentTimeMillis();
            if ("done".equals(in.getAction())) { nm.cancel(id.hashCode()); if (every.isEmpty()) { store(c).edit().remove(id).apply(); } MainActivity.poke(); return; }
            if ("later".equals(in.getAction())) { nm.cancel(id.hashCode()); if (every.isEmpty()) { set(c, id, now + 600000, o.getString("t"), "", timer); } else { set(c, id + "-s", now + 600000, o.getString("t"), "", timer); } MainActivity.poke(); return; }
            PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class).putExtra("page", "day"), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n = new Notification.Builder(c, channel(c, timer)).setSmallIcon(R.drawable.ic_note).setColor(0xffd93c26).setContentTitle(o.getString("t")).setContentText(timer ? "Your timer is up" : "Reminder from Motu").setCategory(timer ? Notification.CATEGORY_ALARM : Notification.CATEGORY_REMINDER)
                .setAutoCancel(true).setContentIntent(open).addAction(act(c, id, "done", "Done")).addAction(act(c, id, "later", timer ? "10 more minutes" : "In 10 minutes")).build();
            if (timer) { n.flags |= Notification.FLAG_INSISTENT; }
            nm.notify(id.hashCode(), n);
            if (!every.isEmpty()) { set(c, id, next(o.getLong("at"), every, now), o.getString("t"), every, timer); } else { o.put("rang", now); store(c).edit().putString(id, o.toString()).apply(); }
            MainActivity.poke();
        } catch (Exception e) { android.util.Log.w("Motu", "reminder", e); }
    }
}
