package com.example.payout;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PayoutMod implements ClientModInitializer {

    // "Isim paid you $1,000" formatı. Sunucudaki mesaj farklıysa burayı düzenle.
    private static final Pattern PAID_PATTERN =
            Pattern.compile("^(\\w{3,16}) paid you \\$([\\d,.]+)\\s*([KkMmBb]?)");

    // Komutlar arası bekleme (tick). 10 tick = 0.5 saniye
    private static final int DELAY_TICKS = 10;

    private static final Random RANDOM = new Random();
    private static final Queue<String> COMMAND_QUEUE = new ArrayDeque<>();
    private static boolean startEnabled = false;
    private static int tickCounter = 0;

    // /announce: her 30 saniyede bir (600 tick) sıradaki mesajı yazar
    private static final int ANNOUNCE_INTERVAL_TICKS = 600;
    private static boolean announceEnabled = false;
    private static int announceCounter = 0;
    private static final List<String> ANNOUNCE_POOL = new ArrayList<>();
    private static String lastAnnounced = "";
    private static final List<String> ANNOUNCE_MESSAGES = List.of(
            "Pay me to coinflip, double or nothing",
            "Coinflip time! Pay me, double or nothing",
            "Double or nothing coinflip, just /pay me",
            "Wanna flip? Pay me, it's double or nothing",
            "Pay me for a coinflip - double or nothing!",
            "Coinflips open, double or nothing, pay me",
            "Feeling lucky? Pay me, double or nothing",
            "Send me a /pay for a double or nothing flip",
            "Double or nothing? Pay me and find out",
            "Flip a coin with me, pay me, double or nothing",
            "Coinflip anyone? Pay me, double or nothing",
            "Try your luck, pay me, double or nothing coinflip",
            "Pay me and we flip, double or nothing",
            "Quick coinflip? Pay me, double or nothing",
            "Double or nothing coinflips, pay me to play",
            "Got some cash? Pay me, double or nothing flip",
            "Coinflip open - pay me, double or nothing",
            "Pay me to start a coinflip, double or nothing",
            "Heads or tails? Pay me, double or nothing",
            "Gamble with me, pay me, double or nothing",
            "Pay me for a flip, it's double or nothing",
            "Take a shot, pay me, double or nothing coinflip",
            "Coinflip right here, pay me, double or nothing",
            "Pay me to flip, double or nothing, good luck",
            "Double or nothing, pay me and I flip",
            "Up for a coinflip? Pay me, double or nothing",
            "Pay me, we flip a coin, double or nothing",
            "Open for coinflips, pay me, double or nothing",
            "Double your money or lose it, pay me to coinflip",
            "Last call for coinflips, pay me, double or nothing"
    );

    @Override
    public void onInitializeClient() {

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {

            // /payout -> sunucudaki herkese /pay isim 1
            dispatcher.register(ClientCommandManager.literal("payout").executes(ctx -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc.player == null || mc.getNetworkHandler() == null) return 0;

                String self = mc.player.getGameProfile().name();
                int count = 0;
                for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
                    String name = entry.getProfile().name();
                    if (name.equalsIgnoreCase(self)) continue;
                    COMMAND_QUEUE.add("pay " + name + " 1");
                    count++;
                }
                ctx.getSource().sendFeedback(Text.literal("§a" + count + " oyuncuya 1 para gönderilecek."));
                return 1;
            }));

            // /start -> otomatik oran sistemini aç/kapat
            dispatcher.register(ClientCommandManager.literal("start").executes(ctx -> {
                startEnabled = !startEnabled;
                ctx.getSource().sendFeedback(Text.literal(startEnabled ? "§aStart AÇIK" : "§cStart KAPALI"));
                return 1;
            }));

            // /announce (veya /anounce) -> 30 saniyede bir reklam mesajı aç/kapat
            for (String name : new String[]{"announce", "anounce"}) {
                dispatcher.register(ClientCommandManager.literal(name).executes(ctx -> {
                    announceEnabled = !announceEnabled;
                    announceCounter = ANNOUNCE_INTERVAL_TICKS; // açılınca ilk mesaj hemen gider
                    ctx.getSource().sendFeedback(Text.literal(announceEnabled ? "§aAnnounce AÇIK" : "§cAnnounce KAPALI"));
                    return 1;
                }));
            }
        });

        // Gelen mesajları dinle
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!startEnabled || overlay) return;
            handleIncoming(message.getString());
        });

        // Announce zamanlayıcısı
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!announceEnabled || mc.player == null || mc.getNetworkHandler() == null) return;
            if (++announceCounter < ANNOUNCE_INTERVAL_TICKS) return;
            announceCounter = 0;
            if (ANNOUNCE_POOL.isEmpty()) {
                // 30 mesajın hepsi bir kere kullanılmadan hiçbiri tekrar etmez
                String last = lastAnnounced;
                ANNOUNCE_POOL.addAll(ANNOUNCE_MESSAGES);
                Collections.shuffle(ANNOUNCE_POOL, RANDOM);
                // yeni turun ilk mesajı, bir önceki turun son mesajıyla aynı olmasın
                if (ANNOUNCE_POOL.size() > 1 && ANNOUNCE_POOL.get(ANNOUNCE_POOL.size() - 1).equals(last)) {
                    Collections.swap(ANNOUNCE_POOL, 0, ANNOUNCE_POOL.size() - 1);
                }
            }
            lastAnnounced = ANNOUNCE_POOL.remove(ANNOUNCE_POOL.size() - 1);
            mc.getNetworkHandler().sendChatMessage(lastAnnounced);
        });

        // Kuyruktaki komutları yavaşça gönder
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.getNetworkHandler() == null) return;
            if (++tickCounter < DELAY_TICKS) return;
            tickCounter = 0;
            String cmd = COMMAND_QUEUE.poll();
            if (cmd != null) mc.getNetworkHandler().sendChatCommand(cmd);
        });
    }

    private static void handleIncoming(String raw) {
        Matcher m = PAID_PATTERN.matcher(raw.trim());
        if (!m.find()) return;

        String sender = m.group(1);
        long amount = parseAmount(m.group(2), m.group(3));
        if (amount <= 0) return;

        long reply;
        if (amount <= 500_000L) {
            reply = RANDOM.nextDouble() < 0.49 ? amount * 2 : 1;
        } else if (amount <= 10_000_000L) {
            reply = RANDOM.nextDouble() < 0.30 ? amount * 2 : 1;
        } else {
            reply = 1;
        }

        COMMAND_QUEUE.add("pay " + sender + " " + reply);
    }

    private static long parseAmount(String number, String suffix) {
        try {
            double value = Double.parseDouble(number.replace(",", ""));
            switch (suffix.toUpperCase()) {
                case "K": value *= 1_000d; break;
                case "M": value *= 1_000_000d; break;
                case "B": value *= 1_000_000_000d; break;
                default: break;
            }
            return Math.round(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
