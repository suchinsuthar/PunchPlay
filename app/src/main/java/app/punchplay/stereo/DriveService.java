package app.punchplay.stereo;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.IBinder;

/** Follows speed and distance by GPS while the car is on, whichever app is in front. */
public final class DriveService extends Service implements LocationListener {
    private boolean listening;

    static void start(Context c) {
        try { c.startForegroundService(new Intent(c, DriveService.class)); } catch (RuntimeException e) { /* Newer Android wants the app in front: tried again when it is. */ }
    }

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("drive", "Trip and speed", NotificationManager.IMPORTANCE_MIN));
        try { startForeground(1, new Notification.Builder(this, "drive").setSmallIcon(R.drawable.ic_note).setContentTitle("PunchPlay follows your trip").build()); } catch (RuntimeException e) { stopSelf(); return; }
        PunchApp.live().service(true);
    }
    @Override public int onStartCommand(Intent i, int flags, int id) { listen(); return START_STICKY; }
    @Override public void onDestroy() { getSystemService(LocationManager.class).removeUpdates(this); PunchApp.live().service(false); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }

    private void listen() {
        if (listening || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
        try { getSystemService(LocationManager.class).requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this); listening = true; } catch (RuntimeException e) { /* A stereo without GPS. */ }
    }

    @Override public void onLocationChanged(Location l) { PunchApp.live().fix(l); }
    @Override public void onStatusChanged(String p, int s, Bundle b) {}
    @Override public void onProviderEnabled(String p) {}
    @Override public void onProviderDisabled(String p) {}
}
