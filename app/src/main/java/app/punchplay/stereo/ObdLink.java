package app.punchplay.stereo;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.SystemClock;
import app.punchplay.obd.Car;
import app.punchplay.obd.Health;
import app.punchplay.obd.Plug;
import app.punchplay.ui.Model;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.UUID;

/** Keeps the connection to the OBD plug: connects by itself, reads round after round, and starts again when it drops. */
final class ObdLink extends Thread {
    interface News { void changed(int state, String note, Car car); void checked(Health h); void ignitionOff(); }

    private static final UUID SERIAL = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    /** Nearly all Wi-Fi plugs use this address. */
    private static final String WIFI = "192.168.0.10";
    private static final int WIFI_PORT = 35000;
    /** A Tata Punch petrol. */
    private static final double ENGINE_LITRES = 1.199;

    private final String address;
    private final News news;
    private volatile boolean stop, check;
    private volatile Closeable open;
    private double litres = Double.NaN;

    ObdLink(String address, News news) { super("OBD plug"); this.address = address; this.news = news; setDaemon(true); }

    void end() { stop = true; interrupt(); Closeable c = open; if (c != null) try { c.close(); } catch (IOException e) { /* Closed already. */ } }
    void check() { check = true; }
    /** Litres used since the last call. NaN while the car doesn't tell. */
    synchronized double take() { double l = litres; litres = Double.NaN; return l; }
    private synchronized void used(double l) { litres = (Double.isNaN(litres) ? 0 : litres) + l; }

    @Override public void run() {
        int wait = 3000;
        while (!stop) {
            try {
                news.changed(Model.CONNECTING, address.equals("wifi") ? "Looking for the plug on Wi-Fi" : "Looking for the plug", null);
                Plug plug = connect();
                wait = 3000;
                talk(plug);
            } catch (IOException | RuntimeException e) {
                if (stop) return;
                String m = String.valueOf(e.getMessage());
                news.changed(Model.CONNECTING, m.contains("Not an OBD") ? "This isn't an OBD plug. Choose another one" : m.contains("Bluetooth is off") ? "Bluetooth is off" : address.equals("wifi") ? "Join the plug's Wi-Fi first" : "Is it in its socket? Trying again", null);
            }
            Closeable c = open;
            open = null;
            if (c != null) try { c.close(); } catch (IOException e) { /* It is gone anyway. */ }
            nap(wait);
            wait = Math.min(30000, wait * 2);
        }
    }

    private void nap(int ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { /* Told to stop: the loop sees it. */ } }

    @SuppressLint("MissingPermission")
    private Plug connect() throws IOException {
        if (address.equals("wifi")) {
            Socket s = new Socket();
            open = s;
            s.connect(new InetSocketAddress(WIFI, WIFI_PORT), 6000);
            s.setTcpNoDelay(true);
            return new Plug(s.getInputStream(), s.getOutputStream());
        }
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || !a.isEnabled()) throw new IOException("Bluetooth is off");
        BluetoothDevice d = a.getRemoteDevice(address);
        a.cancelDiscovery();
        IOException last = null;
        // Cheap plugs don't all announce themselves properly, so there are three ways in.
        for (int way = 0; way < 3 && !stop; way++) {
            BluetoothSocket s = null;
            try {
                s = way == 0 ? d.createRfcommSocketToServiceRecord(SERIAL) : way == 1 ? d.createInsecureRfcommSocketToServiceRecord(SERIAL) : (BluetoothSocket) d.getClass().getMethod("createRfcommSocket", int.class).invoke(d, 1);
                open = s;
                s.connect();
                return new Plug(s.getInputStream(), s.getOutputStream());
            } catch (IOException e) { last = e; } catch (ReflectiveOperationException e) { last = new IOException(e); }
            if (s != null) try { s.close(); } catch (IOException e) { /* Never opened. */ }
            nap(500);
        }
        throw last != null ? last : new IOException("Stopped");
    }

    private void talk(Plug plug) throws IOException {
        while (!stop) {
            Car car = new Car(plug, ENGINE_LITRES, SystemClock::elapsedRealtime);
            car.greet();
            news.changed(Model.PLUG_ONLY, "Switch the ignition on", null);
            while (!stop && !car.discover()) nap(8000);
            if (stop) return;
            news.changed(Model.READY, "", car);
            long last = SystemClock.elapsedRealtime();
            while (!stop && car.step()) {
                long now = SystemClock.elapsedRealtime();
                double l = car.litresPerHour();
                if (!Double.isNaN(l) && now - last < 5000) used(l * (now - last) / 3600000.0);
                last = now;
                if (check) { check = false; try { news.checked(car.check()); } catch (Plug.Silent e) { news.checked(null); } }
                nap(15);
            }
            if (stop) return;
            news.ignitionOff();
        }
    }
}
