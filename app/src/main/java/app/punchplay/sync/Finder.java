package app.punchplay.sync;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * How the phone and the stereo find each other without internet. On a hotspot the phone is the stereo's gateway, so the
 * stereo can always reach it: it says "I am here" to the gateway and to everyone, every few seconds. The phone also asks.
 * These small notes hold an id and a name and nothing about the driver.
 */
public final class Finder {
    /** The stereo listens on Sync.PORT, the phone on the one after it. */
    public static final int PHONE_PORT = Sync.PORT + 1;
    private static final String ASK = "PUNCHPLAY? 1", HERE = "PUNCHPLAY! 1 ";
    public static final class Car { public final String id, name; public final InetAddress at; Car(String id, String name, InetAddress at) { this.id = id; this.name = name; this.at = at; } }
    /** Something to do to a new socket, such as tying it to the Wi-Fi. */
    public interface Ready { void with(DatagramSocket s) throws IOException; }
    private Finder() {}

    /** Is there a hotspot or Wi-Fi at all? */
    public static boolean connected() { return !everyone().isEmpty(); }

    private static List<InetAddress> everyone() {
        List<InetAddress> out = new ArrayList<>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getAddress() instanceof Inet4Address && a.getAddress().isSiteLocalAddress() && a.getBroadcast() != null) out.add(a.getBroadcast());
            }
        } catch (IOException e) { /* No network. */ }
        return out;
    }
    private static void send(DatagramSocket s, String t, InetAddress to, int port) { try { byte[] b = t.getBytes(StandardCharsets.UTF_8); s.send(new DatagramPacket(b, b.length, to, port)); } catch (IOException | RuntimeException e) { /* That way is closed. */ } }

    /** The stereo: answers and announces until stop. gateway may give null. */
    public static void announce(String id, String name, Supplier<InetAddress> gateway, BooleanSupplier stop, Ready ready) throws IOException {
        String here = HERE + id + " " + name;
        try (DatagramSocket s = new DatagramSocket(null)) {
            s.setReuseAddress(true);
            s.setBroadcast(true);
            s.bind(new InetSocketAddress(Sync.PORT));
            s.setSoTimeout(1000);
            ready.with(s);
            long next = 0;
            byte[] b = new byte[300];
            while (!stop.getAsBoolean()) {
                long now = System.nanoTime() / 1_000_000;
                if (now >= next) {
                    next = now + 8000;
                    InetAddress g = gateway.get();
                    if (g != null) send(s, here, g, PHONE_PORT);
                    for (InetAddress a : everyone()) send(s, here, a, PHONE_PORT);
                }
                DatagramPacket p = new DatagramPacket(b, b.length);
                try { s.receive(p); } catch (SocketTimeoutException e) { continue; }
                if (new String(b, 0, p.getLength(), StandardCharsets.UTF_8).equals(ASK)) send(s, here, p.getAddress(), p.getPort());
            }
        }
    }

    /** The phone: asks and listens for so many milliseconds. Gives the first car that is wanted, or null. */
    public static Car look(int ms, Predicate<Car> wanted) throws IOException { return look(ms, wanted, null); }
    /** also: one more address to ask, for the tests. */
    static Car look(int ms, Predicate<Car> wanted, InetAddress also) throws IOException {
        try (DatagramSocket s = new DatagramSocket(null)) {
            s.setReuseAddress(true);
            s.setBroadcast(true);
            try { s.bind(new InetSocketAddress(PHONE_PORT)); } catch (IOException e) { s.bind(new InetSocketAddress(0)); }
            s.setSoTimeout(300);
            long end = System.nanoTime() / 1_000_000 + ms, ask = 0;
            byte[] b = new byte[300];
            while (System.nanoTime() / 1_000_000 < end) {
                long now = System.nanoTime() / 1_000_000;
                if (now >= ask) { ask = now + 1500; for (InetAddress a : everyone()) send(s, ASK, a, Sync.PORT); if (also != null) send(s, ASK, also, Sync.PORT); }
                DatagramPacket p = new DatagramPacket(b, b.length);
                try { s.receive(p); } catch (SocketTimeoutException e) { continue; }
                String t = new String(b, 0, p.getLength(), StandardCharsets.UTF_8);
                if (!t.startsWith(HERE)) continue;
                String[] w = t.substring(HERE.length()).split(" ", 2);
                if (!w[0].matches("[0-9a-f]{16}")) continue;
                Car c = new Car(w[0], w.length > 1 ? w[1].replaceAll("\\p{Cntrl}", "") : "Car", p.getAddress());
                if (wanted.test(c)) return c;
            }
            return null;
        }
    }
}
