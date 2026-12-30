package app.punchplay.fuel;

import static org.junit.Assert.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class FuelTest {
    private static Refuel r(int month, int day, double km, double litres, String marks) { return new Refuel(LocalDateTime.of(2026, month, day, 9, 0), km, litres, litres * 100, marks.contains("full"), marks.contains("light"), marks.contains("missed")); }

    // ---- The same cases Fuel Log checks itself with ----
    @Test public void lightToLight() { assertEquals(350 / 7.0, Mileage.exact(List.of(r(1, 1, 1000, 5, "light"), r(1, 3, 1150, 2, ""), r(1, 5, 1350, 4, "light"))).get(0).kmPerLitre(), 1e-9); }
    @Test public void fullToFull() { assertEquals(400 / 20.0, Mileage.exact(List.of(r(1, 1, 1000, 20, "full"), r(1, 3, 1200, 5, ""), r(1, 5, 1400, 15, "full"))).get(0).kmPerLitre(), 1e-9); }
    @Test public void anyOrder() { assertEquals(350 / 5.0, Mileage.exact(List.of(r(1, 5, 1350, 4, "light"), r(1, 1, 1000, 5, "light"))).get(0).kmPerLitre(), 1e-9); }
    @Test public void estimateNeedsThree() {
        assertTrue(Double.isNaN(Mileage.average(List.of(r(1, 1, 1000, 5, ""), r(1, 2, 1200, 5, "")))));
        assertEquals(40, Mileage.average(List.of(r(1, 1, 1000, 5, ""), r(1, 2, 1200, 5, ""), r(1, 3, 1400, 5, ""))), 1e-9);
    }
    @Test public void missedOneEndsTheStretch() {
        List<Refuel> l = List.of(r(1, 1, 1000, 20, "full"), r(1, 2, 1400, 20, "full"), r(1, 3, 2200, 20, "full missed"), r(1, 4, 2600, 20, "full"));
        assertEquals(2, Mileage.exact(l).size());
        assertEquals(20, Mileage.average(l), 1e-9);
        assertEquals(40, Mileage.average(List.of(r(1, 1, 1000, 5, ""), r(1, 2, 1200, 5, ""), r(1, 3, 2000, 5, "missed"), r(1, 4, 2200, 5, ""))), 1e-9);
    }
    private final List<Refuel> fulls = List.of(r(11, 13, 1000, 20, "full"), r(12, 17, 1400, 20, "full"));
    private List<Refuel> and(Refuel x) { List<Refuel> l = new ArrayList<>(fulls); l.add(x); return l; }
    private static double left(List<Refuel> l, double km) { return Mileage.left(l, 28, 4, km, Double.NaN); }
    @Test public void petrolLeft() {
        assertEquals(28, left(fulls, 1400), 1e-9);
        assertEquals("after 100 km", 23, left(fulls, 1500), 1e-9);
        assertEquals("a part fill adds to what was left", 23, left(and(r(12, 22, 1600, 5, "")), 1600), 1e-9);
        assertEquals("light: reserve plus the fill", 9, left(and(r(12, 23, 1900, 5, "light")), 1900), 1e-9);
        assertEquals("never more than the tank", 28, left(and(r(12, 23, 1420, 25, "")), 1420), 1e-9);
        assertEquals("never less than the last fill", 5, left(and(r(12, 23, 5000, 5, "")), 5000), 1e-9);
    }

    // ---- What PunchPlay adds, with the refuels shown in the design ----
    private final List<Refuel> punch = List.of(r(10, 23, 22545, 29.8, "full"), r(11, 14, 23050, 29.5, "full"), r(12, 4, 23561, 30.2, "full"), r(12, 12, 23800, 10, ""), r(12, 22, 24094, 21, "full"));

    @Test public void figuresOnTheScreens() {
        assertEquals("[17.1, 16.9, 17.2]", Mileage.exact(punch).stream().map(x -> String.format("%.1f", x.kmPerLitre())).collect(java.util.stream.Collectors.toList()).toString());
        assertEquals(17.2, Mileage.last(punch).kmPerLitre(), .05);
        assertEquals(17.2, Mileage.preview(punch, r(12, 30, 24318, 13, "full")), .05);
        assertTrue("a part fill has no average yet", Double.isNaN(Mileage.preview(punch, r(12, 30, 24318, 10, ""))));
        assertEquals(24, Mileage.left(punch, 37, 5, 24318, Double.NaN), .2);
    }

    @Test public void theCarsOwnMeasurementBeatsTheAverage() { assertEquals(37 - 15.5, Mileage.left(punch, 37, 5, 24318, 15.5), 1e-9); }

    @Test public void learnsAtThePump() {
        assertEquals(1, Mileage.correction(List.of()), 0);
        assertEquals(1.1, Mileage.correction(Arrays.asList(new double[] {28, 30.8}, new double[] {27, 29.7})), 1e-9);
        assertEquals("a wrong entry is ignored", 1.1, Mileage.correction(Arrays.asList(new double[] {28, 30.8}, new double[] {27, 3})), 1e-9);
    }

    @Test public void monthlyReport() {
        Map<LocalDate, double[]> days = new HashMap<>();
        double[][] d = {{3, 176, 290}, {10, 174, 280}, {18, 214, 350}, {27, 152, 250}, {29, 83.8, 122}, {30, 18.2, 68}};
        for (double[] x : d) days.put(LocalDate.of(2026, 12, (int) x[0]), new double[] {x[1], x[2]});
        days.put(LocalDate.of(2026, 11, 30), new double[] {99, 99});
        MonthReport m = new MonthReport(YearMonth.of(2026, 12), days, punch);
        assertEquals(818, m.km, 1e-9);
        assertArrayEquals(new double[] {176, 174, 214, 152, 102}, m.weekKm, 1e-9);
        assertEquals(1360, m.minutes);
        assertEquals(6120, m.paid, 1e-9);
        assertEquals("both stretches that ended in December", (511 + 533) / (30.2 + 31), m.kmPerLitre, 1e-9);
        assertEquals(m.litres * 100, m.cost, 1e-6);
        assertEquals("a month without refuels uses the last price", 100, new MonthReport(YearMonth.of(2027, 1), Map.of(LocalDate.of(2027, 1, 2), new double[] {17.07, 30}), punch).cost, 1);
    }
}
