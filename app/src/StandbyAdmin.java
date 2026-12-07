package it.antoniogiudice.ktm690dash;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;

public final class StandbyAdmin extends DeviceAdminReceiver {
    @Override public void onDisabled(Context context, Intent intent) {
        DeepStandby standby = new DeepStandby(context);
        standby.cancelDeadline();
        standby.restore("permesso schermo revocato");
    }
}
