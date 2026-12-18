package com.prashant.motu;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        try {
            if (!c.getSharedPreferences("motu", Context.MODE_PRIVATE).getBoolean("boot", false)) { return; }
            Intent l = new Intent(c, MainActivity.class);
            l.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(l);
        } catch (Exception e) { }
    }
}
