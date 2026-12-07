package it.antoniogiudice.ktm690dash;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class StandbyAlarm extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        new DeepStandby(context).expire();
    }
}
