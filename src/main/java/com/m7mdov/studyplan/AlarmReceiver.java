package com.m7mdov.studyplan;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** يستقبل منبّه انتهاء الجلسة ومنبّه انتهاء مهلة الخروج — يعمل حتى لو التطبيق مقفول. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        TimerCore.createChannels(c);
        String a = i.getAction();
        if (TimerCore.A_DONE.equals(a)) {
            TimerCore.onDone(c);
        } else if (TimerCore.A_LEAVE.equals(a)) {
            TimerCore.resetSession(c);
        }
    }
}
