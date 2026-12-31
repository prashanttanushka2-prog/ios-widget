package com.prashant.motu;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** A daily song is due. */
public class DailyReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        MainActivity m = MainActivity.live;
        if (m != null) { m.dailyDue(); return; }
        try { Intent l = new Intent(c, MainActivity.class); l.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); c.startActivity(l); } catch (Exception e) { }
    }
}
