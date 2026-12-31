package app.punchplay.sync;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Locale;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The talk between phone and stereo, straight over a hotspot or Wi-Fi and never through the internet. The phone begins.
 *
 * Pairing, once: both make a key for this talk only. The phone first sends a sum of its key, so nobody in between can pick
 * a key that fits. Then both show six digits worked out from both keys, and the driver says on both that they are the same.
 * After that they share a secret. Syncing: the secret and new keys for each talk encrypt everything both ways (AES-GCM).
 * That a pairing secret and fresh ECDH keys belong together this way was learned from Fuel Log 1.3.0 (MIT licence, see NOTICE).
 */
public final class Sync {
    public static final int PORT = 47810;
    private static final int VERSION = 1, MOST = 8 << 20;
    private static final byte SYNC = 1, PAIR = 2;
    private static final int OK = 0, UNKNOWN = 1, OTHER_VERSION = 2, NOT_PAIRING = 3;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Why it didn't work, in words for the driver. */
    public static final class Refused extends IOException { Refused(String s) { super(s); } }

    /** What the stereo does with a visitor. */
    public interface Host {
        String id();
        String name();
        /** The secret shared with this phone, or null. */
        byte[] secret(String phone);
        /** Takes in the phone's data and answers with everything. */
        String merge(String phone, String text) throws IOException;
        /** Shows the digits and waits for an answer. False at once if nobody is pairing. */
        boolean pairing();
        boolean same(String phone, String digits);
        void paired(String phone, String name, byte[] secret);
    }
    public interface Compare { boolean same(String car, String digits); }
    public static final class Pairing { public final String id, name; public final byte[] secret; Pairing(String id, String name, byte[] secret) { this.id = id; this.name = name; this.secret = secret; } }

    private Sync() {}

    // ---- The phone's side ----
    /** Sends the phone's text and returns the stereo's. */
    public static String sync(InputStream in, OutputStream out, String me, String car, byte[] secret, String text) throws IOException {
        DataInputStream i = new DataInputStream(in);
        DataOutputStream o = new DataOutputStream(out);
        KeyPair k = pair();
        ByteArrayOutputStream talk = new ByteArrayOutputStream();
        o.writeByte(SYNC);
        o.writeByte(VERSION);
        o.writeUTF(me);
        put(o, k.getPublic().getEncoded(), talk);
        o.flush();
        status(i.readUnsignedByte());
        if (!i.readUTF().equals(car)) throw new Refused("This is another car");
        byte[] theirs = get(i, 200, talk);
        byte[] key = sum("punchplay sync", shared(k, theirs), secret, sum(talk.toByteArray()), bytes(me), bytes(car));
        frame(o, seal(sum("phone", key), zip(text)));
        o.flush();
        return unzip(open(sum("car", key), frame(i)));
    }

    public static Pairing pair(InputStream in, OutputStream out, String me, String name, Compare ask) throws IOException {
        DataInputStream i = new DataInputStream(in);
        DataOutputStream o = new DataOutputStream(out);
        KeyPair k = pair();
        byte[] mine = k.getPublic().getEncoded(), nonce = random(16);
        o.writeByte(PAIR);
        o.writeByte(VERSION);
        o.writeUTF(me);
        o.writeUTF(name);
        put(o, sum("commit", mine, nonce), null);
        o.flush();
        status(i.readUnsignedByte());
        String car = i.readUTF(), carName = name(i.readUTF());
        byte[] theirs = get(i, 200, null), theirNonce = get(i, 16, null);
        put(o, mine, null);
        put(o, nonce, null);
        o.flush();
        byte[] all = sum("pair", shared(k, theirs), mine, theirs, nonce, theirNonce, bytes(me), bytes(car));
        if (!ask.same(carName, digits(mine, theirs, nonce, theirNonce))) { frame(o, new byte[0]); o.flush(); throw new Refused("Pairing was stopped"); }
        frame(o, seal(sum("phone", all), bytes("same")));
        o.flush();
        if (!"same".equals(string(open(sum("car", all), frame(i))))) throw new Refused("Pairing was stopped");
        return new Pairing(car, carName, sum("secret", all));
    }

    private static void status(int s) throws IOException {
        if (s == UNKNOWN) throw new Refused("The stereo doesn't know this phone. Pair them again");
        if (s == OTHER_VERSION) throw new Refused("Update PunchPlay on the phone and on the stereo");
        if (s == NOT_PAIRING) throw new Refused("On the stereo open Settings, Connections, PunchPlay Phone and tap Pair a phone");
        if (s != OK) throw new IOException("Not PunchPlay");
    }

    // ---- The stereo's side ----
    /** One visitor. True if something was synced or paired. */
    public static boolean serve(InputStream in, OutputStream out, Host h) throws IOException {
        DataInputStream i = new DataInputStream(in);
        DataOutputStream o = new DataOutputStream(out);
        int what = i.readUnsignedByte(), version = i.readUnsignedByte();
        if (what != SYNC && what != PAIR) return false;
        String phone = i.readUTF();
        if (!phone.matches("[0-9a-zA-Z]{1,32}")) return false;
        if (version != VERSION) { o.writeByte(OTHER_VERSION); o.flush(); return false; }
        KeyPair k = pair();
        byte[] mine = k.getPublic().getEncoded();
        if (what == SYNC) {
            ByteArrayOutputStream talk = new ByteArrayOutputStream();
            byte[] theirs = get(i, 200, talk), secret = h.secret(phone);
            if (secret == null) { o.writeByte(UNKNOWN); o.flush(); return false; }
            o.writeByte(OK);
            o.writeUTF(h.id());
            put(o, mine, talk);
            o.flush();
            byte[] key = sum("punchplay sync", shared(k, theirs), secret, sum(talk.toByteArray()), bytes(phone), bytes(h.id()));
            String text = unzip(open(sum("phone", key), frame(i)));
            frame(o, seal(sum("car", key), zip(h.merge(phone, text))));
            o.flush();
            return true;
        }
        String name = name(i.readUTF());
        byte[] commit = get(i, 32, null);
        if (!h.pairing()) { o.writeByte(NOT_PAIRING); o.flush(); return false; }
        byte[] nonce = random(16);
        o.writeByte(OK);
        o.writeUTF(h.id());
        o.writeUTF(h.name());
        put(o, mine, null);
        put(o, nonce, null);
        o.flush();
        byte[] theirs = get(i, 200, null), theirNonce = get(i, 16, null);
        if (!MessageDigest.isEqual(commit, sum("commit", theirs, theirNonce))) throw new Refused("Something is between the phone and the stereo. Try another network");
        byte[] all = sum("pair", shared(k, theirs), theirs, mine, theirNonce, nonce, bytes(phone), bytes(h.id()));
        if (!h.same(name, digits(theirs, mine, theirNonce, nonce))) { frame(o, new byte[0]); o.flush(); return false; }
        if (!"same".equals(string(open(sum("phone", all), frame(i))))) return false;
        h.paired(phone, name, sum("secret", all));
        frame(o, seal(sum("car", all), bytes("same")));
        o.flush();
        return true;
    }

    // ---- Tools ----
    public static String newId() { return hex(random(8)); }
    /** A name as it may be shown and kept: one short line. */
    private static String name(String s) { String n = s.replaceAll("\\p{Cntrl}", " ").trim(); return n.isEmpty() ? "Phone" : n.length() > 30 ? n.substring(0, 30) : n; }
    public static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format(Locale.ROOT, "%02x", x)); return s.toString(); }
    public static byte[] unhex(String s) { byte[] b = new byte[s.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16); return b; }
    private static byte[] random(int n) { byte[] b = new byte[n]; RANDOM.nextBytes(b); return b; }
    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    private static String string(byte[] b) { return new String(b, StandardCharsets.UTF_8); }

    private static String digits(byte[]... parts) {
        byte[] s = sum("digits", parts);
        long n = 0;
        for (int i = 0; i < 7; i++) n = n << 8 | s[i] & 255;
        return String.format(Locale.ROOT, "%06d", n % 1000000);
    }

    private static KeyPair pair() throws IOException {
        try { KeyPairGenerator g = KeyPairGenerator.getInstance("EC"); g.initialize(new ECGenParameterSpec("secp256r1"), RANDOM); return g.generateKeyPair(); } catch (GeneralSecurityException e) { throw new IOException(e); }
    }
    private static byte[] shared(KeyPair mine, byte[] theirs) throws IOException {
        try {
            KeyAgreement a = KeyAgreement.getInstance("ECDH");
            a.init(mine.getPrivate());
            a.doPhase(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(theirs)), true);
            return a.generateSecret();
        } catch (GeneralSecurityException | RuntimeException e) { throw new IOException("Bad key", e); }
    }

    private static byte[] sum(byte[] b) { return sum("", b); }
    /** Every part with its length, so that two different lists never give the same sum. */
    private static byte[] sum(String label, byte[]... parts) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            d.update(bytes(label));
            d.update((byte) 0);
            for (byte[] p : parts) { d.update(new byte[] {(byte) (p.length >> 24), (byte) (p.length >> 16), (byte) (p.length >> 8), (byte) p.length}); d.update(p); }
            return d.digest();
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    private static byte[] seal(byte[] key, byte[] plain) throws IOException {
        try {
            byte[] iv = random(12);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            byte[] body = c.doFinal(plain), out = Arrays.copyOf(iv, 12 + body.length);
            System.arraycopy(body, 0, out, 12, body.length);
            return out;
        } catch (GeneralSecurityException e) { throw new IOException(e); }
    }
    private static byte[] open(byte[] key, byte[] b) throws IOException {
        if (b.length < 28) throw new Refused("Pairing was stopped");
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, b, 0, 12));
            return c.doFinal(b, 12, b.length - 12);
        } catch (GeneralSecurityException e) { throw new Refused("The two no longer know each other. Pair them again"); }
    }

    private static void put(DataOutputStream o, byte[] b, ByteArrayOutputStream talk) throws IOException { o.writeShort(b.length); o.write(b); if (talk != null) talk.write(b); }
    private static byte[] get(DataInputStream i, int most, ByteArrayOutputStream talk) throws IOException {
        int n = i.readUnsignedShort();
        if (n > most) throw new IOException("Too long");
        byte[] b = new byte[n];
        i.readFully(b);
        if (talk != null) talk.write(b);
        return b;
    }
    private static void frame(DataOutputStream o, byte[] b) throws IOException { o.writeInt(b.length); o.write(b); }
    private static byte[] frame(DataInputStream i) throws IOException {
        int n = i.readInt();
        if (n < 0 || n > MOST) throw new IOException("Too long");
        byte[] b = new byte[n];
        i.readFully(b);
        return b;
    }
    private static byte[] zip(String s) throws IOException { ByteArrayOutputStream b = new ByteArrayOutputStream(); try (GZIPOutputStream g = new GZIPOutputStream(b)) { g.write(bytes(s)); } return b.toByteArray(); }
    private static String unzip(byte[] z) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPInputStream g = new GZIPInputStream(new ByteArrayInputStream(z))) { byte[] b = new byte[8192]; for (int n; (n = g.read(b)) > 0; ) { out.write(b, 0, n); if (out.size() > MOST) throw new IOException("Too long"); } }
        return string(out.toByteArray());
    }
}
