package com.mctelegrambot.mod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class McTelegramMod implements ClientModInitializer {

    public static final String MOD_ID = "mc-telegram-bot";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    // Поллинг каждые ~2 секунды (40 тиков)
    private static final int POLL_INTERVAL_TICKS = 40;
    private int tickCounter = 0;
    private TelegramPoller poller;

    @Override
    public void onInitializeClient() {
        LOGGER.info("[McTelegramBot] Client mod loaded.");
        TelegramConfig.load();

        // Запускаем поллер один раз при старте клиента
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            poller = new TelegramPoller();
            Thread t = new Thread(poller, "mc-tg-poller");
            t.setDaemon(true);
            t.start();
            LOGGER.info("[McTelegramBot] Telegram poller started.");
        });

        // Каждые 2 секунды отправляем обновление, если включён автообновление
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            tickCounter++;
            if (tickCounter >= POLL_INTERVAL_TICKS) {
                tickCounter = 0;
                if (TelegramConfig.AUTO_UPDATE && poller != null) {
                    poller.flagAutoUpdate();
                }
            }
        });
    }
}
