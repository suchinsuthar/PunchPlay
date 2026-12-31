package app.punchplay.ui;

import app.punchplay.data.Book;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The one line under "Hi Sachin" when the car starts: another one each time, and now and then one that fits the day. */
public final class Hello {
    private Hello() {}

    static final String[] ALWAYS = {
        "Your Punch is ready to drive", "Fasten your seatbelt", "Is everyone buckled up?", "Have a safe and happy drive", "Good to see you again",
        "All set. Where to today?", "Phone away, eyes on the road", "Check your mirrors before you go", "Take it easy and enjoy the road", "Slow is smooth, smooth is safe",
        "Keep your distance, keep your cool", "Someone at home is waiting for you", "Better late than never", "Handbrake off, and away we go", "Smile, it's a good day for a drive",
        "A short honk is enough", "Good music, good road, good mood", "Every safe trip is a good trip",
    };

    /** What fits right now: the petrol, the weather and the hour. */
    static List<String> now(Model m) {
        List<String> l = new ArrayList<>();
        if (m.book.left() < Book.RESERVE) l.add("Petrol is low, fill up soon");
        switch (m.skyIcon) {
            case "fog": l.add("Foggy outside. Lights on, go slow"); break;
            case "rain": case "heavy rain": case "showers": case "drizzle": l.add("Wet road, keep more distance"); break;
            case "storm": case "hail": l.add("Stormy outside. Take extra care"); break;
            case "snow": case "sleet": l.add("Slippery road, brake gently"); break;
            case "wind": l.add("Windy today, hold the wheel firmly"); break;
            default:
        }
        int h = m.now().getHour();
        if (h >= 22 || h < 4) l.add("It's late. Stay fresh, stay alert"); else if (h < 9) l.add("A fresh morning for a drive");
        return l;
    }

    /** Never the same line twice in a row. */
    static String pick(Model m, Random r, String last) {
        List<String> fit = now(m), all = new ArrayList<>(java.util.Arrays.asList(ALWAYS));
        fit.remove(last);
        all.remove(last);
        return !fit.isEmpty() && r.nextInt(5) < 2 ? fit.get(r.nextInt(fit.size())) : all.get(r.nextInt(all.size()));
    }
}
