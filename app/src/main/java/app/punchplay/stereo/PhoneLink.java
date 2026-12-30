package app.punchplay.stereo;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.wifi.WifiManager;
import app.punchplay.sync.Finder;
import app.punchplay.sync.Sync;
import app.punchplay.ui.Screens;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** The stereo's end of the line to PunchPlay on a phone. Nothing listens until a phone is paired or being paired. */
final class PhoneLink implements Sync.Host {
    private final Context c;
    private final Live live;
    private final SharedPreferences prefs;
    /** Id, name, secret in hex, last sync in milliseconds. */
    private final List<String[]> phones = new ArrayList<>();
    private final ThreadPoolExecutor visitors = new ThreadPoolExecutor(0, 4, 20, TimeUnit.SECONDS, new SynchronousQueue<>());
    private final BlockingQueue<Boolean> answer = new ArrayBlockingQueue<>(1);
    private final Object wake = new Object();
    private boolean started;

    PhoneLink(Context c, Live live, SharedPreferences prefs) {
        this.c = c; this.live = live; this.prefs = prefs;
        for (String l : prefs.getString("phones", "").split("\n")) { String[] p = l.split("\t"); if (p.length == 4) phones.add(p); }
        if (prefs.getString("me", "").isEmpty()) prefs.edit().putString("me", Sync.newId()).apply();
        show();
    }

    private void keep() {
        StringBuilder s = new StringBuilder();
        synchronized (phones) { for (String[] p : phones) s.append(String.join("\t", p)).append('\n'); }
        prefs.edit().putString("phones", s.toString()).apply();
        show();
    }
    private void show() {
        List<String[]> l = new ArrayList<>();
        synchronized (phones) {
            for (String[] p : phones) { long t = Long.parseLong(p[3]); l.add(new String[] {p[0], p[1], t == 0 ? "Not synced yet" : "Synced " + LocalDateTime.ofInstant(Instant.ofEpochMilli(t), ZoneId.systemDefault()).format(Screens.WHEN)}); }
        }
        live.phones = l;
    }

    // ---- What the buttons do ----
    void forget(String id) { synchronized (phones) { phones.removeIf(p -> p[0].equals(id)); } keep(); }
    void answer(boolean same) { if (live.digits != null) answer.offer(same); }
    void listen() { synchronized (wake) { wake.notifyAll(); } }

    // ---- Always there while the car is on ----
    void start() {
        if (started) return;
        started = true;
        run("phone", this::door);
        run("phone news", this::announce);
    }
    private interface Work { void run() throws IOException, InterruptedException; }
    private void run(String name, Work w) {
        Thread t = new Thread(() -> { while (true) try { if (!wanted()) synchronized (wake) { wake.wait(60000); } else w.run(); } catch (IOException | RuntimeException e) { try { Thread.sleep(10000); } catch (InterruptedException x) { return; } } catch (InterruptedException e) { return; } }, name);
        t.setDaemon(true);
        t.start();
    }
    private boolean wanted() { synchronized (phones) { return live.pairing || !phones.isEmpty(); } }

    private void door() throws IOException {
        try (ServerSocket s = new ServerSocket()) {
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(Sync.PORT));
            s.setSoTimeout(2000);
            while (wanted()) {
                Socket k;
                try { k = s.accept(); } catch (SocketTimeoutException e) { continue; }
                try { visitors.execute(() -> visit(k)); } catch (RejectedExecutionException e) { k.close(); }
            }
        }
    }
    private void visit(Socket k) {
        try (Socket s = k) {
            s.setSoTimeout(live.pairing ? 100000 : 20000);
            Sync.serve(s.getInputStream(), s.getOutputStream(), this);
        } catch (IOException | RuntimeException e) { if (live.digits != null) live.say("Pairing was stopped"); } finally { live.changed(); }
    }

    private void announce() throws IOException {
        Network n = wifi();
        WifiManager.MulticastLock lock = null;
        // Without this some stereos sleep through a phone that asks everyone.
        try { lock = c.getApplicationContext().getSystemService(WifiManager.class).createMulticastLock("PunchPlay"); lock.acquire(); } catch (RuntimeException e) { /* Then the phone hears us. */ }
        try { Finder.announce(id(), name(), () -> gateway(n), () -> !wanted() || !java.util.Objects.equals(n, wifi()), s -> { if (n != null) n.bindSocket(s); }); }
        finally { if (lock != null) try { lock.release(); } catch (RuntimeException e) { /* Already gone. */ } }
    }
    /** The hotspot or Wi-Fi, also where it has no internet or the stereo has a SIM card of its own. */
    @SuppressWarnings("deprecation")
    private Network wifi() {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        Network[] all = m.getAllNetworks();
        if (all != null) for (Network n : all) { NetworkCapabilities k = m.getNetworkCapabilities(n); if (k != null && k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return n; }
        return null;
    }
    private InetAddress gateway(Network n) {
        LinkProperties p = n == null ? null : c.getSystemService(ConnectivityManager.class).getLinkProperties(n);
        if (p != null) for (RouteInfo r : p.getRoutes()) if (r.isDefaultRoute() && r.getGateway() instanceof Inet4Address) return r.getGateway();
        return null;
    }

    // ---- What a visitor gets ----
    @Override public String id() { return prefs.getString("me", ""); }
    @Override public String name() { return "Tata Punch"; }
    @Override public byte[] secret(String phone) { synchronized (phones) { for (String[] p : phones) if (p[0].equals(phone)) return Sync.unhex(p[2]); } return null; }
    @Override public String merge(String phone, String text) throws IOException {
        String all = live.onMain(() -> live.merge(text));
        long now = live.onMain(live::millis);
        synchronized (phones) { for (String[] p : phones) if (p[0].equals(phone)) p[3] = String.valueOf(now); }
        keep();
        return all;
    }
    @Override public boolean pairing() { return live.pairing && live.digits == null; }
    @Override public boolean same(String phone, String digits) {
        answer.clear();
        live.pairName = phone;
        live.digits = digits;
        live.changed();
        try { return Boolean.TRUE.equals(answer.poll(90, TimeUnit.SECONDS)); } catch (InterruptedException e) { return false; } finally { live.digits = null; }
    }
    @Override public void paired(String phone, String name, byte[] secret) {
        synchronized (phones) { phones.removeIf(p -> p[0].equals(phone)); phones.add(0, new String[] {phone, name, Sync.hex(secret), "0"}); while (phones.size() > 2) phones.remove(2); }
        keep();
        live.pairing = false;
        live.say("Paired with " + name);
    }
}
