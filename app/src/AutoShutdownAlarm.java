package it.antoniogiudice.ktm690dash;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class AutoShutdownAlarm extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        new AutoShutdown(context).update(true);
    }
}
