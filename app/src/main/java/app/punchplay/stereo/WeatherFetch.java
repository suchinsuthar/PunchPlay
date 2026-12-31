package app.punchplay.stereo;

import app.punchplay.common.Net;
import app.punchplay.data.Sky;
import app.punchplay.ui.Model;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Weather and air quality from Open-Meteo, which is free and needs no account. Only a rough position is sent, to about 1 km.
 * From Car Home 1.3.0 by Tanmay Pandey (MIT licence, see NOTICE).
 */
final class WeatherFetch {
    String temp, sky, icon, air = "";
    final List<Model.Hour> hours = new ArrayList<>();

    /** Not for the main thread. The answer is kept as text, so the last weather shows at once after a start. */
    static String fetch(double lat, double lon) throws IOException, JSONException {
        String at = String.format(Locale.ROOT, "latitude=%.2f&longitude=%.2f&timezone=auto", lat, lon);
        JSONObject both = new JSONObject();
        both.put("sky", new JSONObject(Net.get("https://api.open-meteo.com/v1/forecast?" + at + "&current=temperature_2m,weather_code,visibility,is_day,wind_speed_10m&hourly=temperature_2m,weather_code,visibility,precipitation_probability,wind_speed_10m&forecast_hours=7", 500000)));
        try { both.put("air", new JSONObject(Net.get("https://air-quality-api.open-meteo.com/v1/air-quality?" + at + "&hourly=pm2_5,pm10&past_hours=24&forecast_hours=1", 500000))); } catch (IOException e) { /* The weather is still worth showing. */ }
        return both.toString();
    }

    static WeatherFetch read(String saved) throws JSONException {
        WeatherFetch w = new WeatherFetch();
        JSONObject both = new JSONObject(saved), f = both.getJSONObject("sky"), now = f.getJSONObject("current"), hour = f.getJSONObject("hourly");
        w.temp = Math.round(now.getDouble("temperature_2m")) + "°";
        String[] look = Sky.look(now.optInt("weather_code"), now.optInt("is_day", 1) == 1, now.optDouble("visibility", 9999), now.optDouble("wind_speed_10m", 0), 0);
        w.icon = look[0];
        w.sky = look[1];
        JSONObject air = both.optJSONObject("air");
        if (air != null) { int aqi = Sky.aqi(list(air, "pm2_5"), list(air, "pm10")); if (aqi > 0) w.air = "AQI " + aqi + ", " + Sky.air(aqi); }
        JSONArray t = hour.getJSONArray("time"), wind = hour.optJSONArray("wind_speed_10m"); // An older forecast on the stereo has no wind yet.
        for (int k = 1; k < Math.min(7, t.length()); k++) {
            int h = Integer.parseInt(t.getString(k).substring(11, 13)), c = hour.getJSONArray("weather_code").optInt(k), chance = hour.getJSONArray("precipitation_probability").optInt(k);
            boolean day = Sky.isDay(LocalDateTime.parse(t.getString(k)).toInstant(ZoneOffset.ofTotalSeconds(f.optInt("utc_offset_seconds"))).toEpochMilli(), f.getDouble("latitude"), f.getDouble("longitude"));
            String[] l = Sky.look(c, day, hour.getJSONArray("visibility").optDouble(k, 9999), wind == null ? 0 : wind.optDouble(k, 0), chance);
            w.hours.add(new Model.Hour((h % 12 == 0 ? 12 : h % 12) + (h < 12 ? " am" : " pm"), l[0], Math.round(hour.getJSONArray("temperature_2m").optDouble(k)) + "°", l[1]));
        }
        return w;
    }

    private static double[] list(JSONObject air, String what) throws JSONException {
        JSONArray a = air.getJSONObject("hourly").getJSONArray(what);
        int from = Math.max(0, a.length() - 24);
        double[] out = new double[a.length() - from];
        for (int i = 0; i < out.length; i++) out[i] = a.isNull(from + i) ? Double.NaN : a.optDouble(from + i, Double.NaN);
        return out;
    }
}
