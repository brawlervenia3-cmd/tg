package com.mctelegrambot.mod;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.client.network.ClientPlayerEntity;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Фоновый поток: long-poll Telegram -> обрабатывает команды -> отвечает данными игрока.
 */
public class TelegramPoller implements Runnable {

    private long offset = 0;
    private final AtomicBoolean autoUpdateFlag = new AtomicBoolean(false);

    /** Вызывается из тик-хука для авто-обновления. */
    public void flagAutoUpdate() {
        autoUpdateFlag.set(true);
    }

    @Override
    public void run() {
        // Ждём заполнения конфига
        while (TelegramConfig.BOT_TOKEN.isEmpty() || TelegramConfig.BOT_TOKEN.equals("YOUR_BOT_TOKEN_HERE")) {
            sleep(5000);
        }

        TelegramApi.sendMessage("✅ <b>McTelegramBot запущен!</b>\nНапиши /start чтобы получить свои данные.");

        while (!Thread.currentThread().isInterrupted()) {
            // Авто-обновление
            if (autoUpdateFlag.getAndSet(false)) {
                ClientPlayerEntity player = MinecraftClient.getInstance().player;
                if (player != null) {
                    TelegramApi.sendMessage(buildPlayerInfo(player));
                }
            }

            // Получаем команды из Telegram
            String json = TelegramApi.getUpdates(offset);
            if (json != null) {
                processUpdates(json);
            }
            sleep(300);
        }
    }

    // ── Обработка апдейтов ────────────────────────────────────────────────────

    private void processUpdates(String json) {
        List<String> updates = splitObjects(extractBetween(json, "\"result\":[", "]"));
        for (String upd : updates) {
            try {
                long updateId = parseLong(upd, "\"update_id\":");
                if (updateId >= offset) offset = updateId + 1;

                String msgBlock = extractBlock(upd, "\"message\":{");
                if (msgBlock == null) continue;

                // Проверяем, что это наш chat_id
                long chatId = parseLong(msgBlock, "\"id\":");
                if (String.valueOf(chatId).equals(TelegramConfig.CHAT_ID)) {
                    String text = extractStringValue(msgBlock, "\"text\":\"");
                    if (text != null) handleCommand(text.trim().toLowerCase());
                }
            } catch (Exception e) {
                McTelegramMod.LOGGER.warn("[McTelegramBot] Ошибка обработки апдейта: {}", e.getMessage());
            }
        }
    }

    private void handleCommand(String text) {
        switch (text.split("\\s+")[0]) {
            case "/start", "/info", "/я" -> {
                ClientPlayerEntity player = MinecraftClient.getInstance().player;
                if (player == null) {
                    TelegramApi.sendMessage("⚠️ Игрок не в игре. Зайди на сервер и попробуй снова.");
                } else {
                    TelegramApi.sendMessage(buildPlayerInfo(player));
                }
            }
            case "/help" -> TelegramApi.sendMessage(
                    "📖 <b>Команды:</b>\n\n" +
                    "/start или /info — вся информация о тебе\n" +
                    "/help — эта справка\n\n" +
                    "<i>Авто-обновление настраивается в конфиге мода (auto_update=true)</i>"
            );
            default -> TelegramApi.sendMessage("❓ Неизвестная команда. Напиши /help");
        }
    }

    // ── Сбор данных игрока ────────────────────────────────────────────────────

    private String buildPlayerInfo(ClientPlayerEntity p) {
        MinecraftClient mc = MinecraftClient.getInstance();

        // --- Сервер ---
        String serverAddr = "Одиночная игра";
        if (mc.getCurrentServerEntry() != null) {
            ServerInfo si = mc.getCurrentServerEntry();
            serverAddr = si.address;
            if (si.name != null && !si.name.isEmpty() && !si.name.equals(si.address)) {
                serverAddr = si.name + " (" + si.address + ")";
            }
        }

        // --- Режим игры ---
        String gameMode = "Неизвестно";
        if (mc.interactionManager != null) {
            gameMode = switch (mc.interactionManager.getCurrentGameMode()) {
                case SURVIVAL  -> "⚔️ Выживание";
                case CREATIVE  -> "🎨 Творческий";
                case ADVENTURE -> "🗺️ Приключение";
                case SPECTATOR -> "👻 Наблюдатель";
            };
        }

        // --- Координаты ---
        int x = (int) p.getX();
        int y = (int) p.getY();
        int z = (int) p.getZ();
        String dim = getDimension(p);

        // --- Статы ---
        float hp    = p.getHealth();
        float maxHp = p.getMaxHealth();
        int food    = p.getHungerManager().getFoodLevel();
        int xpLvl   = p.experienceLevel;
        float armor = p.getArmor();

        // --- Эффекты ---
        StringBuilder effects = new StringBuilder();
        Collection<StatusEffectInstance> fx = p.getStatusEffects();
        if (!fx.isEmpty()) {
            for (StatusEffectInstance e : fx) {
                int secs = e.getDuration() / 20;
                effects.append("   • ").append(e.getEffectType().value().getName().getString())
                       .append(" ").append(toRoman(e.getAmplifier() + 1))
                       .append(" (").append(secs).append("с)\n");
            }
        } else {
            effects.append("   нет\n");
        }

        // --- Инвентарь ---
        Map<String, Integer> itemMap = new LinkedHashMap<>();
        int totalItems = 0;
        // Слоты 0-8 — хотбар, 9-35 — рюкзак, 36-39 — броня, 40 — доп рука
        for (int i = 0; i < p.getInventory().size(); i++) {
            ItemStack stack = p.getInventory().getStack(i);
            if (!stack.isEmpty()) {
                String name = stack.getItem().getName().getString();
                itemMap.merge(name, stack.getCount(), Integer::sum);
                totalItems += stack.getCount();
            }
        }

        // Хотбар отдельно
        StringBuilder hotbar = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getStack(i);
            String mark = (i == p.getInventory().selectedSlot) ? "✋" : "  ";
            hotbar.append(mark).append(i + 1).append(". ");
            if (s.isEmpty()) hotbar.append("<i>пусто</i>");
            else hotbar.append(escape(s.getItem().getName().getString()))
                       .append(s.getCount() > 1 ? " ×" + s.getCount() : "");
            hotbar.append("\n");
        }

        // Броня
        String[] armorNames = new String[4];
        String[] armorSlots = {"Шлем", "Нагрудник", "Поножи", "Ботинки"};
        for (int i = 0; i < 4; i++) {
            ItemStack s = p.getInventory().getStack(36 + i);
            armorNames[3 - i] = s.isEmpty() ? "<i>нет</i>" : escape(s.getItem().getName().getString());
        }

        // Топ предметов в рюкзаке
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(itemMap.entrySet());
        sorted.sort((a, b) -> b.getValue() - a.getValue());
        StringBuilder invTop = new StringBuilder();
        int shown = 0;
        for (Map.Entry<String, Integer> e : sorted) {
            invTop.append("   • ").append(escape(e.getKey()))
                  .append(": <code>").append(e.getValue()).append("</code>\n");
            if (++shown >= 15) {
                invTop.append("   <i>...и ещё ").append(sorted.size() - 15).append(" типов</i>\n");
                break;
            }
        }
        if (invTop.isEmpty()) invTop.append("   (пусто)\n");

        // --- Собираем сообщение ---
        return "🎮 <b>" + escape(p.getName().getString()) + "</b>\n" +
               "🌐 Сервер: <code>" + escape(serverAddr) + "</code>\n" +
               "🕹 Режим: " + gameMode + "\n\n" +

               "📍 <b>Координаты</b>\n" +
               "   X <code>" + x + "</code>  Y <code>" + y + "</code>  Z <code>" + z + "</code>\n" +
               "   Мир: <b>" + dim + "</b>\n\n" +

               "❤️ Здоровье: <code>" + String.format("%.1f", hp) + "/" + String.format("%.1f", maxHp) + "</code>  " +
               hpBar(hp, maxHp) + "\n" +
               "🍗 Голод:     <code>" + food + "/20</code>  " + foodBar(food) + "\n" +
               "🛡 Броня:     <code>" + (int) armor + "/20</code>\n" +
               "✨ Уровень:   <code>" + xpLvl + "</code>\n\n" +

               "👟 <b>Броня:</b>\n" +
               "   🪖 " + armorNames[0] + "\n" +
               "   🥼 " + armorNames[1] + "\n" +
               "   👖 " + armorNames[2] + "\n" +
               "   👟 " + armorNames[3] + "\n\n" +

               "🌟 <b>Эффекты:</b>\n" + effects +
               "\n🔧 <b>Хотбар:</b>\n" + hotbar +
               "\n📦 <b>Инвентарь (" + totalItems + " предм.):</b>\n" + invTop;
    }

    // ── Вспомогательные ───────────────────────────────────────────────────────

    private static String getDimension(ClientPlayerEntity p) {
        String key = p.getWorld().getRegistryKey().getValue().toString();
        return switch (key) {
            case "minecraft:overworld"  -> "Обычный мир";
            case "minecraft:the_nether" -> "Нижний мир";
            case "minecraft:the_end"    -> "Край";
            default -> key;
        };
    }

    private static String hpBar(float hp, float max) {
        int filled = Math.round(hp / max * 10);
        return "❤".repeat(Math.max(0, filled)) + "🖤".repeat(Math.max(0, 10 - filled));
    }

    private static String foodBar(int food) {
        int filled = food / 2;
        return "🍖".repeat(Math.max(0, filled)) + "🦴".repeat(Math.max(0, 10 - filled));
    }

    private static String toRoman(int n) {
        return switch (n) { case 1->"I"; case 2->"II"; case 3->"III"; case 4->"IV"; case 5->"V"; default->String.valueOf(n); };
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    // ── Минимальный JSON-парсер (без внешних библиотек) ───────────────────────

    private static String extractBetween(String s, String start, String end) {
        if (s == null) return "";
        int i = s.indexOf(start);
        if (i < 0) return "";
        int from = i + start.length();
        int to = s.lastIndexOf(end);
        if (to <= from) return "";
        return s.substring(from, to);
    }

    private static String extractBlock(String s, String key) {
        int start = s.indexOf(key);
        if (start < 0) return null;
        start += key.length() - 1;
        int depth = 0;
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') depth--;
            sb.append(c);
            if (depth == 0) return sb.toString();
        }
        return null;
    }

    private static List<String> splitObjects(String s) {
        List<String> list = new ArrayList<>();
        if (s == null || s.isBlank()) return list;
        int depth = 0, start = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '{') { if (depth++ == 0) start = i; }
            else if (c == '}') { if (--depth == 0 && start >= 0) { list.add(s.substring(start, i + 1)); start = -1; } }
        }
        return list;
    }

    private static long parseLong(String s, String key) {
        int i = s.indexOf(key);
        if (i < 0) return 0;
        int from = i + key.length();
        while (from < s.length() && s.charAt(from) == ' ') from++;
        int to = from;
        while (to < s.length() && (Character.isDigit(s.charAt(to)) || s.charAt(to) == '-')) to++;
        try { return Long.parseLong(s.substring(from, to)); } catch (NumberFormatException e) { return 0; }
    }

    private static String extractStringValue(String s, String key) {
        int i = s.indexOf(key);
        if (i < 0) return null;
        int from = i + key.length();
        StringBuilder sb = new StringBuilder();
        boolean esc = false;
        for (int j = from; j < s.length(); j++) {
            char c = s.charAt(j);
            if (esc) { sb.append(c); esc = false; continue; }
            if (c == '\\') { esc = true; continue; }
            if (c == '"') break;
            sb.append(c);
        }
        return sb.toString();
    }
}
