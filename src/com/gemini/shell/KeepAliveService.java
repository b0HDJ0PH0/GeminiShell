package com.gemini.shell;
import android.app.*;
import android.content.*;
import android.os.*;

public class KeepAliveService extends Service {
private PowerManager.WakeLock wakeLock;
private boolean isWakeLocked = false;
private static final String CH_ID = "gshell_keepalive";

@Override
public void onCreate() {
super.onCreate();
if (Build.VERSION.SDK_INT >= 26) {
try {
Class<?> chCls = Class.forName("android.app.NotificationChannel");
Object ch = chCls.getConstructor(String.class, CharSequence.class, int.class).newInstance(CH_ID, "Gemini Shell", 2);
chCls.getMethod("setShowBadge", boolean.class).invoke(ch, false);
Object nm = getSystemService(NOTIFICATION_SERVICE);
nm.getClass().getMethod("createNotificationChannel", chCls).invoke(nm, ch);
} catch (Exception ignored) {}
}
PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GeminiShell::WakeLock");
startForeground(1, buildNotif());
}

@Override
public int onStartCommand(Intent intent, int flags, int startId) {
if (intent != null && intent.getAction() != null) {
String act = intent.getAction();
if ("ACTION_WAKELOCK".equals(act)) {
if (!isWakeLocked) {
if (!wakeLock.isHeld()) wakeLock.acquire();
isWakeLocked = true;
} else {
if (wakeLock.isHeld()) wakeLock.release();
isWakeLocked = false;
}
((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, buildNotif());
} else if ("ACTION_EXIT".equals(act)) {
if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
stopForeground(true);
stopSelf();
System.exit(0);
}
}
return START_STICKY;
}

@SuppressWarnings("deprecation")
private Notification buildNotif() {
Intent openApp = new Intent(this, MainActivity.class);
openApp.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
PendingIntent piOpen = PendingIntent.getActivity(this, 0, openApp, PendingIntent.FLAG_UPDATE_CURRENT);
Intent wlIntent = new Intent(this, KeepAliveService.class);
wlIntent.setAction("ACTION_WAKELOCK");
PendingIntent piWl = PendingIntent.getService(this, 1, wlIntent, PendingIntent.FLAG_UPDATE_CURRENT);
Intent exitIntent = new Intent(this, KeepAliveService.class);
exitIntent.setAction("ACTION_EXIT");
PendingIntent piExit = PendingIntent.getService(this, 2, exitIntent, PendingIntent.FLAG_UPDATE_CURRENT);
Notification.Builder b = new Notification.Builder(this);
if (Build.VERSION.SDK_INT >= 26) {
try { b.getClass().getMethod("setChannelId", String.class).invoke(b, CH_ID); } catch (Exception ignored) {}
}
b.setContentTitle("Gemini Shell активен")
.setContentText(isWakeLocked ? "Процессор: WakeLock ВКЛ" : "Удерживается в памяти")
.setSmallIcon(R.drawable.icon)
.setOngoing(true)
.setContentIntent(piOpen)
.addAction(0, isWakeLocked ? "WakeLock: ВКЛ" : "Запросить WakeLock", piWl)
.addAction(0, "Выход", piExit);
return b.build();
}

@Override
public void onDestroy() {
if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
super.onDestroy();
}

@Override
public IBinder onBind(Intent intent) { return null; }
}
