package com.buffy.wakehub.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Reads and updates the small shared wake queue row in Supabase.
 * It uses only the publishable key. No secret key is in the app.
 * Pure Java so the HTTP calls can be tested against a local fake server.
 */
public final class WakeQueueClient {
    public static final String DEFAULT_BASE = "https://tlkvwteyhlplrnszjhqv.supabase.co";
    public static final String PUBLISHABLE_KEY = "sb_publishable_rqTZkbcMU_wDP2Gx3bAlGA_93DZvSr8";
    public static final String ROW_ID = "wake_queue";

    public static final class ApiException extends Exception {
        public final int code;

        public ApiException(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    private final String baseUrl;
    private final String key;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;

    public WakeQueueClient() {
        this(DEFAULT_BASE, PUBLISHABLE_KEY, 10000, 20000);
    }

    public WakeQueueClient(String baseUrl, String key, int connectTimeoutMs, int readTimeoutMs) {
        this.baseUrl = baseUrl == null || baseUrl.trim().isEmpty() ? DEFAULT_BASE : baseUrl.trim();
        this.key = key == null ? "" : key.trim();
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
    }

    /** Read the wake_queue row data. Does not write anything. */
    public JSONObject fetchData() throws IOException, ApiException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(baseUrl + "/rest/v1/workshop_ledger?id=eq." + ROW_ID + "&select=id,data");
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(connectTimeoutMs);
            connection.setReadTimeout(readTimeoutMs);
            connection.setUseCaches(false);
            connection.setRequestProperty("apikey", key);
            connection.setRequestProperty("Authorization", "Bearer " + key);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "WakeHub/0.3");

            int code = connection.getResponseCode();
            InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String raw = stream == null ? "" : readAll(stream);
            if (code >= 400) throw new ApiException(code, errorText(code, raw));

            JSONArray rows;
            try {
                rows = new JSONArray(raw);
            } catch (JSONException e) {
                throw new ApiException(code, "Supabase sent an unexpected reply.");
            }
            if (rows.length() == 0) {
                throw new ApiException(404, "The shared wake_queue row was not found in Supabase.");
            }
            JSONObject row = rows.optJSONObject(0);
            if (row == null) throw new ApiException(500, "Supabase sent an unexpected row.");
            JSONObject data = row.optJSONObject("data");
            if (data == null) data = new JSONObject();
            TeamPlan.ensureIds(data);
            return data;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * Save the wake_queue row data. Uses a POST upsert because Android's
     * HttpURLConnection does not allow the PATCH method.
     */
    public void saveData(JSONObject data) throws IOException, ApiException {
        if (data == null) throw new ApiException(400, "No queue data to save.");
        HttpURLConnection connection = null;
        try {
            URL url = new URL(baseUrl + "/rest/v1/workshop_ledger");
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(connectTimeoutMs);
            connection.setReadTimeout(readTimeoutMs);
            connection.setDoOutput(true);
            connection.setUseCaches(false);
            connection.setRequestProperty("apikey", key);
            connection.setRequestProperty("Authorization", "Bearer " + key);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal");
            connection.setRequestProperty("User-Agent", "WakeHub/0.3");

            JSONObject body = new JSONObject();
            try {
                body.put("id", ROW_ID);
                body.put("data", data);
            } catch (JSONException e) {
                throw new ApiException(400, "Could not build the queue update.");
            }
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(bytes);
            }

            int code = connection.getResponseCode();
            InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String raw = stream == null ? "" : readAll(stream);
            if (code >= 400) throw new ApiException(code, errorText(code, raw));
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * Mark one message done or failed. Reads the row fresh first, so messages
     * added by another writer are kept. Retries a short time on network errors.
     * Returns false when the message id is not in the row any more.
     */
    public boolean markStatus(String id, boolean ok, String error) throws IOException, ApiException {
        IOException lastIo = null;
        ApiException lastApi = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                JSONObject fresh = fetchData();
                if (!TeamPlan.markStatus(fresh, id, ok, error)) return false;
                saveData(fresh);
                return true;
            } catch (ApiException e) {
                if (e.code >= 400 && e.code < 500 && e.code != 408 && e.code != 429) throw e;
                lastApi = e;
            } catch (IOException e) {
                lastIo = e;
            }
            if (attempt < 2) sleep(500L * (attempt + 1));
        }
        if (lastApi != null) throw lastApi;
        if (lastIo != null) throw lastIo;
        throw new IOException("Could not update the wake queue.");
    }

    public static String errorText(int code, String raw) {
        String detail = "";
        try {
            JSONObject o = new JSONObject(raw == null ? "" : raw);
            detail = Target.clean(o.optString("message", o.optString("hint", "")));
            if (detail.length() > 100) detail = detail.substring(0, 97) + "...";
        } catch (Exception ignored) {
            // Keep the plain HTTP message.
        }
        if (code == 401 || code == 403) {
            return "Supabase refused the publishable key." + (detail.isEmpty() ? "" : " " + detail);
        }
        return "Supabase answered with HTTP " + code + (detail.isEmpty() ? "." : ": " + detail);
    }

    private static String readAll(InputStream in) throws IOException {
        StringBuilder out = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buffer = new char[4096];
            int n;
            while ((n = reader.read(buffer)) != -1) out.append(buffer, 0, n);
        }
        return out.toString();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
