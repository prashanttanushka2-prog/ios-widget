package com.prashant.samurai;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.AlarmClock;
import android.widget.RemoteViews;

/** Time and date for the home screen. The phone keeps it ticking, so it uses no battery of its own. */
public class ClockWidget extends AppWidgetProvider {
    /** dark letters on the two light skies, cream on the two dark ones */
    static RemoteViews look(Context c, int phase) {
        RemoteViews v = new RemoteViews(c.getPackageName(), phase == Scene.MORN || phase == Scene.DAY ? R.layout.clock_light : R.layout.clock);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }
    /** called by the wallpaper when the sky changes */
    static void refresh(Context c, int phase) {
        AppWidgetManager m = AppWidgetManager.getInstance(c); if (m == null) { return; }
        for (int id : m.getAppWidgetIds(new ComponentName(c, ClockWidget.class))) { m.updateAppWidget(id, look(c, phase)); }
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c, new Player(c).phase()); }
}
