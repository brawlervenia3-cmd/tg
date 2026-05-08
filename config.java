package com.mctelegrambot.mod;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

public class TelegramConfig {

    public static String BOT_TOKEN      = "8791285027:AAFXmGnNeERZSLOp2mnVWZjNpBqD-mmoPDw";
    public static String CHAT_ID        = "8790423713";   // Telegram chat ID игрока
    public static boolean AUTO_UPDATE   = true; // Авто-отправка каждые 2 сек

    private static final Path CONFIG_PATH =
            Paths.get(System.getProperty("user.home"))
                 .resolve(".minecraft").resolve("config").resolve("mc-telegram-bot.properties");

    public static void load() {
        if (!Files.exists(CONFIG_PATH)) {
            createDefault();
            McTelegramMod.LOGGER.warn("[McTelegramBot] Конфиг создан: {}", CONFIG_PATH);
            McTelegramMod.LOGGER.warn("[McTelegramBot] Заполни bot_token и chat_id, затем перезапусти игру.");
            return;
        }

        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(CONFIG_PATH)) {
            props.load(in);
        } catch (IOException e) {
            McTelegramMod.LOGGER.error("[McTelegramBot] Ошибка чтения конфига: {}", e.getMessage());
            return;
        }

        BOT_TOKEN   = props.getProperty("bot_token",   "").trim();
        CHAT_ID     = props.getProperty("chat_id",     "").trim();
        AUTO_UPDATE = Boolean.parseBoolean(props.getProperty("auto_update", "false").trim());

        if (BOT_TOKEN.isEmpty() || CHAT_ID.isEmpty()) {
            McTelegramMod.LOGGER.error("[McTelegramBot] bot_token или chat_id не заполнены в конфиге!");
        } else {
            McTelegramMod.LOGGER.info("[McTelegramBot] Конфиг загружен. chat_id={}", CHAT_ID);
        }
    }

    private static void createDefault() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(CONFIG_PATH))) {
                w.println("# ==============================");
                w.println("# McTelegramBot — конфиг мода");
                w.println("# ==============================");
                w.println();
                w.println("# 1. Создай бота у @BotFather в Telegram -> получишь токен");
                w.println("bot_token=YOUR_BOT_TOKEN_HERE");
                w.println();
                w.println("# 2. Напиши @userinfobot в Telegram -> скопируй свой Id");
                w.println("chat_id=YOUR_CHAT_ID_HERE");
                w.println();
                w.println("# 3. Авто-обновление данных каждые 2 сек (true/false)");
                w.println("auto_update=false");
            }
        } catch (IOException e) {
            McTelegramMod.LOGGER.error("[McTelegramBot] Не удалось создать конфиг: {}", e.getMessage());
        }
    }
}
