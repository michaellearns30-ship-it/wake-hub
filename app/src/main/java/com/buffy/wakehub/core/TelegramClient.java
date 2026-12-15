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
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Minimal Telegram Bot API client. Talks straight from the phone to Telegram.
 * The token is kept out of logs and error messages.
 * Pure Java so the protocol can be tested against a local fake server.
 */
public final class TelegramClient {
    public static final String DEFAULT_BASE = "https://api.telegram.org";
    private static final Pattern TOKEN_SHAPE = Pattern.compile("^[0-9]{5,15}:[A-Za-z0-9_-]{20,}$");

    public static final class ApiException extends Exception {
        public final int code;
        public final String description;

        ApiException(int code, String description) {
            super(description);
            this.code = code;
            this.description = description == null ? "" : description;
        }
    }

    public static final class BotInfo {
        public final long id;
        public final String username;

        BotInfo(long id, String username) {
            this.id = id;
            this.username = username == null ? "" : username;
        }
    }

    public static final class Update {
        public final long updateId;
        public final long chatId;
        public final String text;
        public final boolean fromBot;

        Update(long updateId, long chatId, String text, boolean fromBot) {
            this.updateId = updateId;
            this.chatId = chatId;
            this.text = text == null ? "" : text;
            this.fromBot = fromBot;
        }
    }

    private final String token;
    private final String baseUrl;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;

    public TelegramClient(String token) {
        this(token, DEFAULT_BASE, 10000, 45000);
    }

    public TelegramClient(String token, String baseUrl, int connectTimeoutMs, int readTimeoutMs) {
        this.token = Target.clean(token);
        this.baseUrl = (baseUrl == null || baseUrl.trim().isEmpty() ? DEFAULT_BASE : baseUrl.trim());
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
    }

    public static boolean looksLikeToken(String token) {
        return token != null && TOKEN_SHAPE.matcher(token.trim()).matches();
    }

    public BotInfo getMe() throws IOException, ApiException {
        try {
            JSONObject result = call("getMe", new JSONObject(), Math.min(readTimeoutMs, 20000))
                    .getJSONObject("result");
            return new BotInfo(result.optLong("id", 0), result.optString("username", ""));
        } catch (JSONException e) {
            throw new ApiException(0, "Telegram sent an unexpected reply.");
        }
    }

    public List<Update> getUpdates(long offset, int timeoutSec) throws IOException, ApiException {
        try {
            JSONObject body = new JSONObject();
            body.put("offset", offset);
            body.put("timeout", timeoutSec);
            JSONArray allowed = new JSONArray();
            allowed.put("message");
            body.put("allowed_updates", allowed);

            JSONObject response = call("getUpdates", body, readTimeoutMs);
            JSONArray result = response.optJSONArray("result");
            List<Update> out = new ArrayList<>();
            if (result == null) return out;
            for (int i = 0; i < result.length(); i++) {
                JSONObject item = result.optJSONObject(i);
                if (item == null) continue;
                long updateId = item.optLong("update_id", 0);
                JSONObject message = item.optJSONObject("message");
                if (message == null) {
                    out.add(new Update(updateId, 0, "", false));
                    continue;
                }
                JSONObject chat = message.optJSONObject("chat");
                JSONObject from = message.optJSONObject("from");
                long chatId = chat == null ? 0 : chat.optLong("id", 0);
                String text = message.optString("text", "");
                boolean fromBot = from != null && from.optBoolean("is_bot", false);
                out.add(new Update(updateId, chatId, text, fromBot));
            }
            return out;
        } catch (JSONException e) {
            throw new ApiException(0, "Telegram sent an unexpected reply.");
        }
    }

    public void sendMessage(long chatId, String text) throws IOException, ApiException {
        try {
            JSONObject body = new JSONObject();
            body.put("chat_id", chatId);
            String message = text == null ? "" : text;
            if (message.length() > 3900) message = message.substring(0, 3897) + "...";
            body.put("text", message);
            body.put("disable_web_page_preview", true);
            call("sendMessage", body, Math.min(readTimeoutMs, 20000));
        } catch (JSONException e) {
            throw new ApiException(0, "Telegram sent an unexpected reply.");
        }
    }

    private JSONObject call(String method, JSONObject body, int readTimeout) throws IOException, ApiException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(baseUrl + "/bot" + token + "/" + method);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(connectTimeoutMs);
            connection.setReadTimeout(readTimeout);
            connection.setDoOutput(true);
            connection.setUseCaches(false);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "WakeHub/0.1");

            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            // Do not use fixed-length streaming here: HttpURLConnection then hides
            // the JSON error body of a 401 reply behind HttpRetryException.
            try (OutputStream out = connection.getOutputStream()) {
                out.write(bytes);
            }

            int code = connection.getResponseCode();
            InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String raw = stream == null ? "" : readAll(stream);
            JSONObject reply;
            try {
                reply = new JSONObject(raw);
            } catch (JSONException e) {
                if (code >= 400) throw new ApiException(code, "Telegram answered with HTTP " + code + ".");
                throw new ApiException(code, "Telegram sent an unexpected reply.");
            }
            if (!reply.optBoolean("ok", false)) {
                throw new ApiException(code, reply.optString("description", "Telegram said no."));
            }
            return reply;
        } finally {
            if (connection != null) connection.disconnect();
        }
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
}
