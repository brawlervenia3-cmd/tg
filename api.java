package com.mctelegrambot.mod;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class TelegramApi {

    private static final String BASE = "https://api.telegram.org/bot";
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** Отправить HTML-сообщение в чат игрока. */
    public static void sendMessage(String text) {
        if (TelegramConfig.BOT_TOKEN.isEmpty() || TelegramConfig.CHAT_ID.isEmpty()) return;
        try {
            String body = "chat_id=" + URLEncoder.encode(TelegramConfig.CHAT_ID, StandardCharsets.UTF_8)
                    + "&parse_mode=HTML"
                    + "&disable_web_page_preview=true"
                    + "&text=" + URLEncoder.encode(text, StandardCharsets.UTF_8);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(BASE + TelegramConfig.BOT_TOKEN + "/sendMessage"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .timeout(Duration.ofSeconds(10))
                    .build();

            CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            McTelegramMod.LOGGER.error("[McTelegramBot] sendMessage ошибка: {}", e.getMessage());
        }
    }

    /**
     * Long-poll getUpdates (таймаут 30 сек).
     * offset = последний update_id + 1.
     */
    public static String getUpdates(long offset) {
        if (TelegramConfig.BOT_TOKEN.isEmpty()) return null;
        try {
            String url = BASE + TelegramConfig.BOT_TOKEN
                    + "/getUpdates?timeout=30&offset=" + offset;

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .GET()
                    .timeout(Duration.ofSeconds(40))
                    .build();

            HttpResponse<String> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
            return resp.body();
        } catch (Exception e) {
            McTelegramMod.LOGGER.error("[McTelegramBot] getUpdates ошибка: {}", e.getMessage());
            return null;
        }
    }
}
