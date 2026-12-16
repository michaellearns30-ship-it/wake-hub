package com.buffy.wakehub;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import com.buffy.wakehub.core.BotEngine;
import com.buffy.wakehub.core.TelegramClient;

import java.io.IOException;
import java.util.List;

/**
 * A foreground phone listener. It polls Telegram directly, so no computer or
 * server of ours is needed. It runs only while a token is set and listening is on.
 */
public class WakeService extends Service {
    private static final int ONGOING_ID = 1001;
    private static final int POLL_TIMEOUT_SEC = 10;
    private static volatile WakeService current;

    private volatile boolean alive = false;
    private Thread worker;

    public static boolean isRunning() {
        WakeService service = current;
        return service != null && service.alive;
    }

    /** Starts the listener if it is allowed and not already running. */
    public static void ensureRunning(Context c) {
        if (isRunning()) return;
        Context app = c.getApplicationContext();
        if (Store.token(app).isEmpty() || !Store.enabled(app)) return;
        startListener(app);
    }

    private static void startListener(Context app) {
        try {
            app.startForegroundService(new Intent(app, WakeService.class));
        } catch (Exception e) {
            Store.setStatus(app, "error", "Android did not let the listener start. Open Wake Hub and tap Try again.");
        }
    }

    public static void stop(Context c) {
        Context app = c.getApplicationContext();
        app.stopService(new Intent(app, WakeService.class));
    }

    /** Stops the old connection, then starts a fresh one after a short pause. */
    public static void restart(Context c) {
        final Context app = c.getApplicationContext();
        app.stopService(new Intent(app, WakeService.class));
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!Store.token(app).isEmpty() && Store.enabled(app)) startListener(app);
        }, 250L);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        alive = true;
        current = this;
        WakeRunner.ensureChannels(this);
        Store.setStatus(this, "starting", "Starting the phone listener…");
        Notification notification = WakeRunner.buildListenerNotification(
                this, "starting", "Starting the phone listener…");
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ONGOING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(ONGOING_ID, notification);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String token = Store.token(this);
        if (token.isEmpty() || !Store.enabled(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (worker == null || !worker.isAlive()) {
            worker = new Thread(this::runWorker, "wake-hub-listener");
            worker.start();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        alive = false;
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }
        if (current == this) {
            current = null;
            Store.setStatus(this, "stopped", "The phone listener is off.");
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void runWorker() {
        final String token = Store.token(this);
        final TelegramClient client = new TelegramClient(token);
        long offset = Store.offset(this);
        TelegramClient.BotInfo info = null;
        boolean firstPoll = true;

        while (alive) {
            if (!Store.enabled(this) || !token.equals(Store.token(this))) break;
            try {
                if (info == null) {
                    info = client.getMe();
                    if (!alive) break;
                    Store.setBotUsername(this, info.username);
                    updateWaitingStatus(info.username);
                }
                if (firstPoll) {
                    firstPoll = false;
                    updateWaitingStatus(info.username);
                }

                List<TelegramClient.Update> updates = client.getUpdates(offset, POLL_TIMEOUT_SEC);
                if (!alive) break;

                for (TelegramClient.Update update : updates) {
                    if (update.updateId >= offset) {
                        offset = update.updateId + 1;
                        Store.setOffset(this, offset);
                    }
                    if (update.fromBot || update.text.trim().isEmpty()) continue;

                    String reply = new BotEngine(new PhoneHost()).handleUpdate(update.chatId, update.text);
                    updateWaitingStatus(info.username);
                    if (reply != null && !reply.isEmpty()) {
                        try {
                            client.sendMessage(update.chatId, reply);
                        } catch (Exception ignored) {
                            if (!alive) break;
                        }
                    }
                }

                Store.setLastPollAt(this, System.currentTimeMillis());
                updateWaitingStatus(info.username);
            } catch (TelegramClient.ApiException e) {
                if (!alive) break;
                String detail;
                long backoff;
                if (e.code == 401 || e.code == 404) {
                    detail = "Telegram rejected the bot token. Open Wake Hub and paste the token again.";
                    backoff = 15000L;
                } else if (e.code == 409) {
                    detail = "Another listener or a webhook is using this bot token. Only one listener can use it.";
                    backoff = 8000L;
                } else if (e.code == 429) {
                    detail = "Telegram asked Wake Hub to slow down. Retrying…";
                    backoff = 10000L;
                } else {
                    detail = "Telegram error: " + shortText(e.description);
                    backoff = 5000L;
                }
                updateOngoing("error", detail);
                sleepUnlessStopped(backoff);
            } catch (IOException e) {
                if (!alive) break;
                updateOngoing("offline", "Phone is offline or Telegram did not answer. Retrying…");
                sleepUnlessStopped(5000L);
            } catch (RuntimeException e) {
                if (!alive) break;
                updateOngoing("error", "The listener hit a problem. Retrying…");
                sleepUnlessStopped(5000L);
            }
        }
    }

    private void updateWaitingStatus(String username) {
        if (Store.linkedChat(this) != 0) {
            updateOngoing("listening", "Linked. Send \"wake all\" any time.");
        } else {
            String who = username == null || username.isEmpty() ? "your bot" : "@" + username;
            updateOngoing("waiting", "Text \"wake all\" to " + who + " to link this phone.");
        }
    }

    private void updateOngoing(String status, String detail) {
        if (!alive) return;
        if (status.equals(Store.status(this)) && detail.equals(Store.detail(this))) return;
        Store.setStatus(this, status, detail);
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(ONGOING_ID, WakeRunner.buildListenerNotification(this, status, detail));
        }
    }

    private void sleepUnlessStopped(long ms) {
        long end = System.currentTimeMillis() + ms;
        while (alive && System.currentTimeMillis() < end) {
            try {
                Thread.sleep(Math.min(250L, Math.max(1L, end - System.currentTimeMillis())));
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private static String shortText(String value) {
        if (value == null) return "unknown";
        String v = value.trim();
        return v.length() > 90 ? v.substring(0, 87) + "..." : v;
    }

    private final class PhoneHost implements BotEngine.Host {
        @Override
        public long linkedChatId() {
            return Store.linkedChat(WakeService.this);
        }

        @Override
        public void linkChat(long chatId) {
            Store.setLinkedChat(WakeService.this, chatId);
        }

        @Override
        public String wake(String filter, String source, String message) {
            return WakeRunner.wakeNowSync(WakeService.this.getApplicationContext(), filter, message, source);
        }

        @Override
        public String wakeTeam(String source) {
            return WakeRunner.teamWakeSync(WakeService.this.getApplicationContext(), source);
        }

        @Override
        public String describeTeamStatus() {
            return WakeRunner.teamStatusSync(WakeService.this);
        }

        @Override
        public String describeStatus() {
            return WakeRunner.statusSummary(WakeService.this);
        }
    }
}
