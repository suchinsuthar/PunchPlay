package app.punchplay.ui;

/** The square code that leads a phone's camera to the phone app in the newest release on GitHub. Drawn from fixed rows. */
final class Qr {
    static final String LINK = "https://github.com/suchinsuthar/PunchPlay/releases/latest/download/PunchPlay-Phone.apk";
    private static final int SIZE = 41;
    private static final String[] ROWS = ("1fc5f80867f," + "104065ee841," + "1740953ab5d," + "1743fc8d85d," + "174e2def05d," + "105b4247f41," + "1fd5555557f," + "5deb3f00," + "12db80992a0," + "7b9b1c19cf," + "ac89b4de2e," + "48037db4b7," + "a400abcbca," + "395f8f31aa," + "87ecd50a63," + "eabda9a962," + "11fbcbf092a," + "1289d138865," + "7c2148589f," + "1a0aec46329," + "d4d2f318cf," + "21b8595103," + "1735a806b6," + "d2712df68f," + "1e54c99a9c3," + "13a127986aa," + "460596dd33," + "162768de941," + "1360cbe2123," + "702fa4bfa9," + "16f30703937," + "6bfabe4ca9," + "127423bf1f5," + "1ea191919," + "1fcc8a11552," + "10528bf6515," + "174db1715f9," + "1751c390fdd," + "1746bd39b17," + "1048fcce9a2," + "1fd337d093a").split(",");
    private Qr() {}

    /** Always dark on white, or cameras don't read it. */
    static void draw(Pen p, float x, float y, float size) {
        p.box(x, y, size, size, 12, 0xFFFFFFFF);
        float one = size / (SIZE + 8), ox = x + 4 * one, oy = y + 4 * one;
        for (int r = 0; r < SIZE; r++) {
            String b = new java.math.BigInteger(ROWS[r], 16).setBit(SIZE).toString(2).substring(1);
            for (int c = 0; c < SIZE; c++) {
                int n = 0;
                while (c + n < SIZE && b.charAt(c + n) == '1') n++;
                if (n > 0) p.box(ox + c * one, oy + r * one, n * one + .15f, one + .15f, 0, 0xFF000000);
                c += n;
            }
        }
    }
}
