package com.buffy.wakehub;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import com.buffy.wakehub.core.NtfyWakePlan;

/**
 * Reads ntfy push notifications while Android allows Wake Hub notification
 * access. Only the exact "Wake Buffy" notification starts a Freebuff send.
 * The Telegram listener in WakeService keeps running as before.
 */
public class NtfyWakeListener extends NotificationListenerService {
    private static volatile NtfyWakeListener instance;
    private String lastKey = "";
    private long lastPostTime = 0L;

    public static boolean isConnected() {
        return instance != null;
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        instance = this;
    }

    @Override
    public void onListenerDisconnected() {
        if (instance == this) instance = null;
        super.onListenerDisconnected();
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        Notification notification = sbn.getNotification();
        if (notification == null) return;

        Bundle extras = notification.extras;
        CharSequence title = extras == null ? null : extras.getCharSequence(Notification.EXTRA_TITLE);
        String titleText = title == null ? "" : String.valueOf(title);
        if (!NtfyWakePlan.isWakeNotification(sbn.getPackageName(), titleText)) return;

        // Some Android builds post the same notification twice. Send once.
        String key = sbn.getKey();
        long postTime = sbn.getPostTime();
        synchronized (this) {
            if (key != null && key.equals(lastKey) && postTime == lastPostTime) return;
            lastKey = key == null ? "" : key;
            lastPostTime = postTime;
        }

        WakeRunner.wakeBuffyAsync(getApplicationContext(), WakeRunner.SOURCE_NTFY);
    }
}
