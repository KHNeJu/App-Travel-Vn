package vn.travelvn.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;

public class WeatherServiceTest {
    @Test
    public void matchesTheRequestedForecastDate() throws Exception {
        JSONArray dates = new JSONArray("[\"2026-12-15\",\"2026-12-16\",\"2026-12-17\"]");
        assertEquals(1, WeatherService.forecastIndex(dates, "2026-12-16"));
    }

    @Test
    public void doesNotSubstituteTheFirstDayWhenRequestedDateIsOutsideForecast() throws Exception {
        JSONArray dates = new JSONArray("[\"2026-12-15\",\"2026-12-16\"]");
        assertEquals(-1, WeatherService.forecastIndex(dates, "2027-01-12"));
    }

    @Test
    public void emptyTargetUsesTodayAndEmptyForecastIsUnavailable() throws Exception {
        JSONArray dates = new JSONArray("[\"2026-12-15\"]");
        assertEquals(0, WeatherService.forecastIndex(dates, ""));
        assertTrue(WeatherService.forecastIndex(new JSONArray(), "2026-12-15") < 0);
    }
}
