package app.punchplay.fuel;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/** A month in figures. Petrol used is worked out from the distance: what was paid that month may still be in the tank. */
public final class MonthReport {
    public final YearMonth month;
    /** In the days 1 to 7, 8 to 14 and so on. */
    public final double[] weekKm = new double[5];
    public final double km, kmPerLitre, litres, cost, paid;
    public final long minutes;

    /** days: km and minutes driven on each day. */
    public MonthReport(YearMonth month, Map<LocalDate, double[]> days, List<Refuel> refuels) {
        this.month = month;
        double k = 0, min = 0;
        for (Map.Entry<LocalDate, double[]> d : days.entrySet()) {
            if (!YearMonth.from(d.getKey()).equals(month)) continue;
            k += d.getValue()[0];
            min += d.getValue()[1];
            weekKm[(d.getKey().getDayOfMonth() - 1) / 7] += d.getValue()[0];
        }
        km = k;
        minutes = Math.round(min);
        double sKm = 0, sL = 0, p = 0, l = 0, before = Double.NaN;
        for (Mileage.Stretch x : Mileage.exact(refuels)) if (YearMonth.from(x.end.when).equals(month)) { sKm += x.km; sL += x.litres; }
        for (Refuel r : Mileage.sorted(refuels)) {
            YearMonth m = YearMonth.from(r.when);
            if (m.equals(month)) { p += r.paid; l += r.litres; } else if (m.isBefore(month)) before = r.price();
        }
        paid = p;
        kmPerLitre = sL > 0 ? sKm / sL : Mileage.average(refuels);
        litres = km / kmPerLitre;
        cost = litres * (l > 0 ? p / l : before);
    }

    public double costPerKm() { return cost / km; }
}
