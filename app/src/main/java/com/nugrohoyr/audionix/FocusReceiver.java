package com.nugrohoyr.audionix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Alarm pergantian fase Mode Fokus. */
public class FocusReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (FocusSession.isOverdue(context)) FocusSession.advance(context);
    }
}
