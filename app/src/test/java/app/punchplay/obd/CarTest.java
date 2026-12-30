package app.punchplay.obd;

import static org.junit.Assert.*;
import java.io.IOException;
import java.util.List;
import org.junit.Test;

public class CarTest {
    private final PretendPlug p = new PretendPlug();
    private long ms = 1000;
    private final Car car = new Car(new Plug(p.in, p.out), 1.199, () -> ms);

    private void run(int seconds) throws IOException { for (int i = 0; i < seconds * 10; i++) { ms += 100; assertTrue(car.step()); } }

    @Test public void findsWhatThisCarGivesAndReadsIt() throws IOException {
        car.greet();
        assertTrue(car.discover());
        assertEquals(12, car.gives().size());
        assertFalse(car.gives().contains(Pid.FUEL_LEVEL));
        run(15);
        assertEquals(820, car.now(Pid.RPM), .01);
        assertEquals(88, car.now(Pid.COOLANT), .01);
        assertEquals(14.1, car.battery(), .01);
        assertEquals(14.06, car.now(Pid.TRIM_LONG), .01);
        assertEquals(31, car.now(Pid.INTAKE_TEMP), .01);
        assertEquals(600, car.now(Pid.RUN_TIME), .01);
        assertTrue("never makes a number up", Double.isNaN(car.now(Pid.FUEL_LEVEL)));
        assertEquals("idling uses a little under a litre an hour", .8, car.litresPerHour(), .2);
        assertTrue("standing", Double.isNaN(car.kmPerLitre()));
    }

    @Test public void asksForSeveralAtOnceAndForFastOnesMoreOften() throws IOException {
        car.greet(); car.discover(); p.asked.clear(); run(30);
        int rpm = 0, air = 0, bundled = 0;
        for (String q : p.asked) { for (int i = 2; i + 1 < q.length(); i += 2) { String c = q.substring(i, i + 2); if (c.equals("0C")) rpm++; if (c.equals("0F")) air++; } if (q.length() > 4) bundled++; }
        assertTrue("engine speed about 3 times a second: " + rpm, rpm > 80);
        assertTrue("intake air every few seconds: " + air, air >= 5 && air <= 8);
        assertTrue(bundled > 20);
    }

    @Test public void askingOneByOneWhenThePlugCantBundle() throws IOException {
        p.bundles = false;
        car.greet(); car.discover(); run(20);
        assertEquals(820, car.now(Pid.RPM), .01);
        assertEquals(88, car.now(Pid.COOLANT), .01);
        assertEquals(12, car.gives().stream().filter(x -> !Double.isNaN(car.now(x))).count());
    }

    @Test public void cheapPlugWithZerosAndAMissedAnswer() throws IOException {
        p.zeros = true;
        car.greet(); car.discover(); run(3);
        p.mute = 1;
        run(3);
        assertEquals(820, car.now(Pid.RPM), .01);
    }

    @Test public void ignitionOffThenOnAgain() throws IOException {
        p.ignition = false;
        car.greet();
        assertFalse(car.discover());
        assertEquals("the plug still knows the battery", 12.4, car.battery(), .01);
        p.ignition = true;
        assertTrue(car.discover());
        run(5);
        p.ignition = false;
        boolean on = true;
        for (int i = 0; i < 100 && on; i++) { ms += 100; on = car.step(); }
        assertFalse("notices that the car went quiet", on);
        ms += 20000;
        assertTrue("old numbers disappear", Double.isNaN(car.now(Pid.RPM)));
    }

    @Test(expected = IOException.class) public void pulledOut() throws IOException { car.greet(); car.discover(); p.unplugged = true; ms += 1000; car.step(); }

    @Test public void kmPerLitreOnTheRoad() throws IOException {
        p.car.put(0x0D, "40"); p.car.put(0x0C, "2134"); p.car.put(0x0B, "2D"); // 64 km/h, 2125 rpm, 45 kPa
        car.greet(); car.discover(); run(10);
        assertEquals(19, car.kmPerLitre(), 4);
        p.car.put(0x5E, "0050"); // 4 L/h from the car itself
        car.discover(); run(10);
        assertEquals("the car's own figure wins", 16, car.kmPerLitre(), .01);
    }

    @Test public void lastMinuteForTheGraph() throws IOException {
        car.greet(); car.discover(); run(90);
        List<double[]> m = car.lastMinute(Pid.RPM);
        assertTrue(m.size() > 150);
        assertTrue(m.get(0)[0] <= 60000 && m.get(0)[0] > 58000);
        p.car.put(0x0C, "1F40"); run(2);
        assertEquals(820, car.low(Pid.RPM), .01);
        assertEquals(2000, car.high(Pid.RPM), .01);
    }

    @Test public void checkUp() throws IOException {
        car.greet(); car.discover(); run(15);
        Health h = car.check();
        assertTrue(h.engineLight);
        assertEquals("[P0171]", h.codes.toString());
        assertEquals("P0171: Too little petrol for the air", h.lines.get(0).title);
        assertEquals(2, h.toLookAt()); // The code, and the extra petrol that goes with it.
        assertEquals(Health.LOOK, h.worst());
        assertEquals(7, h.tests);
        assertEquals(7, h.testsReady);
    }

    @Test public void codesOfNewAndOldCars() {
        assertEquals("[P0301, P0420, U0100]", Answer.codes(List.of("4303030104 20C100".replace(" ", "")), 0x43, true).toString());
        assertEquals("split over lines", 5, Answer.codes(List.of("00C", "0:430503010302", "1:030304200171AA"), 0x43, true).size());
        assertEquals("[P0133, C0035]", Answer.codes(List.of("43013340350000"), 0x43, false).toString());
        assertEquals("[]", Answer.codes(List.of("4300"), 0x43, true).toString());
        assertEquals("[]", Answer.codes(List.of("NODATA"), 0x43, false).toString());
        assertEquals("two computers mixed up are not believed", 0, Answer.messages(List.of("00A", "00A", "0:430403010302", "0:430403010302", "1:03030420AAAAAA"), 0x43).size());
    }

    @Test public void onlyEverReads() throws IOException {
        car.greet(); car.discover(); run(20); car.check();
        for (String q : p.asked) assertTrue(q, q.startsWith("AT") || q.startsWith("01") || q.equals("03") || q.equals("07"));
    }
}
