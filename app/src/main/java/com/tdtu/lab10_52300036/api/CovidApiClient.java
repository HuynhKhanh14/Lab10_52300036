package com.tdtu.lab10_52300036.api;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tdtu.lab10_52300036.R;
import com.tdtu.lab10_52300036.model.CountryItem;
import com.tdtu.lab10_52300036.model.CovidStats;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class CovidApiClient {

    public interface StatsCallback {
        void onSuccess(CovidStats stats);
        void onError(String message);
    }

    public interface CountriesCallback {
        void onSuccess(List<CountryItem> countries);
        void onError(String message);
    }

    private static final String PREFS_NAME = "covid19_prefs";
    private static final String KEY_RAPIDAPI = "rapidapi_key";
    private static final String RAPIDAPI_HOST = "covid-19-data.p.rapidapi.com";
    private static final String RAPIDAPI_BASE = "https://covid-19-data.p.rapidapi.com";
    private static final String FALLBACK_BASE = "https://disease.sh/v3/covid-19";

    private final Context appContext;
    private final OkHttpClient client;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public CovidApiClient(Context context) {
        this.appContext = context.getApplicationContext();
        this.client = new OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    public String getRapidApiKey() {
        SharedPreferences prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String saved = prefs.getString(KEY_RAPIDAPI, "");
        if (saved != null && !saved.trim().isEmpty()) {
            return saved.trim();
        }
        String fromRes = appContext.getString(R.string.rapidapi_key);
        if (fromRes != null && !fromRes.equals("YOUR_RAPIDAPI_KEY") && !fromRes.trim().isEmpty()) {
            return fromRes.trim();
        }
        return "";
    }

    public void saveRapidApiKey(String key) {
        SharedPreferences prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_RAPIDAPI, key == null ? "" : key.trim()).apply();
    }

    public void fetchGlobalTotals(StatsCallback callback) {
        executor.execute(() -> {
            String apiKey = getRapidApiKey();
            if (!apiKey.isEmpty()) {
                try {
                    CovidStats rapid = fetchRapidTotals(apiKey);
                    postStatsSuccess(callback, rapid);
                    return;
                } catch (Exception ignored) {
                    // Fallback sang API tương đương nếu key hết hạn hoặc chưa hợp lệ
                }
            }
            try {
                CovidStats fallback = fetchFallbackTotals();
                postStatsSuccess(callback, fallback);
            } catch (Exception e) {
                postStatsError(callback, "Không tải được số liệu toàn cầu: " + e.getMessage());
            }
        });
    }

    public void fetchCountryStats(String countryName, StatsCallback callback) {
        executor.execute(() -> {
            String apiKey = getRapidApiKey();
            if (!apiKey.isEmpty()) {
                try {
                    CovidStats rapid = fetchRapidCountry(countryName, apiKey);
                    postStatsSuccess(callback, rapid);
                    return;
                } catch (Exception ignored) {
                    // Fallback sang API tương đương
                }
            }
            try {
                CovidStats fallback = fetchFallbackCountry(countryName);
                postStatsSuccess(callback, fallback);
            } catch (Exception e) {
                postStatsError(callback, "Không tải được số liệu cho " + countryName + ": " + e.getMessage());
            }
        });
    }

    public void fetchCountries(CountriesCallback callback) {
        executor.execute(() -> {
            String apiKey = getRapidApiKey();
            if (!apiKey.isEmpty()) {
                try {
                    List<CountryItem> rapid = fetchRapidCountries(apiKey);
                    postCountriesSuccess(callback, rapid);
                    return;
                } catch (Exception ignored) {
                    // Fallback sang API tương đương
                }
            }
            try {
                List<CountryItem> fallback = fetchFallbackCountries();
                postCountriesSuccess(callback, fallback);
            } catch (Exception e) {
                postCountriesError(callback, "Không tải được danh sách quốc gia: " + e.getMessage());
            }
        });
    }

    private CovidStats fetchRapidTotals(String apiKey) throws IOException {
        Request request = new Request.Builder()
                .url(RAPIDAPI_BASE + "/totals")
                .addHeader("X-RapidAPI-Key", apiKey)
                .addHeader("X-RapidAPI-Host", RAPIDAPI_HOST)
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("HTTP " + response.code());
            }
            JsonArray arr = JsonParser.parseString(response.body().string()).getAsJsonArray();
            if (arr.size() == 0) {
                throw new IOException("Empty response");
            }
            JsonObject obj = arr.get(0).getAsJsonObject();
            return new CovidStats(
                    "All Countries",
                    getLong(obj, "confirmed"),
                    getLong(obj, "recovered"),
                    getLong(obj, "critical"),
                    getLong(obj, "deaths"),
                    getString(obj, "lastUpdate", getString(obj, "lastChange", formatIsoNow())),
                    "RapidAPI"
            );
        }
    }

    private CovidStats fetchRapidCountry(String countryName, String apiKey) throws IOException {
        String encoded = URLEncoder.encode(countryName, StandardCharsets.UTF_8.name());
        Request request = new Request.Builder()
                .url(RAPIDAPI_BASE + "/country?name=" + encoded)
                .addHeader("X-RapidAPI-Key", apiKey)
                .addHeader("X-RapidAPI-Host", RAPIDAPI_HOST)
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("HTTP " + response.code());
            }
            JsonArray arr = JsonParser.parseString(response.body().string()).getAsJsonArray();
            if (arr.size() == 0) {
                throw new IOException("Country not found");
            }
            JsonObject obj = arr.get(0).getAsJsonObject();
            return new CovidStats(
                    getString(obj, "country", countryName),
                    getLong(obj, "confirmed"),
                    getLong(obj, "recovered"),
                    getLong(obj, "critical"),
                    getLong(obj, "deaths"),
                    getString(obj, "lastUpdate", getString(obj, "lastChange", formatIsoNow())),
                    "RapidAPI"
            );
        }
    }

    private List<CountryItem> fetchRapidCountries(String apiKey) throws IOException {
        Request request = new Request.Builder()
                .url(RAPIDAPI_BASE + "/help/countries")
                .addHeader("X-RapidAPI-Key", apiKey)
                .addHeader("X-RapidAPI-Host", RAPIDAPI_HOST)
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("HTTP " + response.code());
            }
            JsonArray arr = JsonParser.parseString(response.body().string()).getAsJsonArray();
            List<CountryItem> list = new ArrayList<>();
            list.add(new CountryItem("All Countries", "ALL", true));
            for (JsonElement el : arr) {
                JsonObject obj = el.getAsJsonObject();
                String name = getString(obj, "name", "");
                String code = getString(obj, "alpha2code", "");
                if (!name.isEmpty()) {
                    list.add(new CountryItem(name, code, false));
                }
            }
            return list;
        }
    }

    private CovidStats fetchFallbackTotals() throws IOException {
        Request request = new Request.Builder()
                .url(FALLBACK_BASE + "/all")
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("HTTP " + response.code());
            }
            JsonObject obj = JsonParser.parseString(response.body().string()).getAsJsonObject();
            return new CovidStats(
                    "All Countries",
                    getLong(obj, "cases"),
                    getLong(obj, "recovered"),
                    getLong(obj, "critical"),
                    getLong(obj, "deaths"),
                    formatEpochIso(getLong(obj, "updated")),
                    "disease.sh"
            );
        }
    }

    private CovidStats fetchFallbackCountry(String countryName) throws IOException {
        String encoded = URLEncoder.encode(countryName, StandardCharsets.UTF_8.name()).replace("+", "%20");
        Request request = new Request.Builder()
                .url(FALLBACK_BASE + "/countries/" + encoded + "?strict=false")
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("HTTP " + response.code());
            }
            JsonObject obj = JsonParser.parseString(response.body().string()).getAsJsonObject();
            return new CovidStats(
                    getString(obj, "country", countryName),
                    getLong(obj, "cases"),
                    getLong(obj, "recovered"),
                    getLong(obj, "critical"),
                    getLong(obj, "deaths"),
                    formatEpochIso(getLong(obj, "updated")),
                    "disease.sh"
            );
        }
    }

    private List<CountryItem> fetchFallbackCountries() throws IOException {
        Request request = new Request.Builder()
                .url(FALLBACK_BASE + "/countries?sort=cases")
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("HTTP " + response.code());
            }
            JsonArray arr = JsonParser.parseString(response.body().string()).getAsJsonArray();
            List<CountryItem> countries = new ArrayList<>();
            for (JsonElement el : arr) {
                JsonObject obj = el.getAsJsonObject();
                String name = getString(obj, "country", "");
                String iso2 = "";
                if (obj.has("countryInfo") && obj.get("countryInfo").isJsonObject()) {
                    iso2 = getString(obj.getAsJsonObject("countryInfo"), "iso2", "");
                }
                if (!name.isEmpty()) {
                    countries.add(new CountryItem(name, iso2, false));
                }
            }
            Collections.sort(countries, (a, b) -> a.name.compareToIgnoreCase(b.name));
            countries.add(0, new CountryItem("All Countries", "ALL", true));
            return countries;
        }
    }

    private long getLong(JsonObject obj, String key) {
        if (obj.has(key) && !obj.get(key).isJsonNull()) {
            try {
                return obj.get(key).getAsLong();
            } catch (Exception ignored) {
                return 0L;
            }
        }
        return 0L;
    }

    private String getString(JsonObject obj, String key, String defValue) {
        if (obj.has(key) && !obj.get(key).isJsonNull()) {
            return obj.get(key).getAsString();
        }
        return defValue;
    }

    private String formatEpochIso(long millis) {
        Date date = millis > 0 ? new Date(millis) : new Date();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US);
        String formatted = sdf.format(date);
        // Chuyển +0700 thành +07:00 cho chuẩn ISO-8601 như hình mẫu đề bài
        if (formatted.length() > 5) {
            return formatted.substring(0, formatted.length() - 2) + ":" + formatted.substring(formatted.length() - 2);
        }
        return formatted;
    }

    private String formatIsoNow() {
        return formatEpochIso(System.currentTimeMillis());
    }

    private void postStatsSuccess(StatsCallback callback, CovidStats stats) {
        mainHandler.post(() -> callback.onSuccess(stats));
    }

    private void postStatsError(StatsCallback callback, String msg) {
        mainHandler.post(() -> callback.onError(msg));
    }

    private void postCountriesSuccess(CountriesCallback callback, List<CountryItem> countries) {
        mainHandler.post(() -> callback.onSuccess(countries));
    }

    private void postCountriesError(CountriesCallback callback, String msg) {
        mainHandler.post(() -> callback.onError(msg));
    }
}
