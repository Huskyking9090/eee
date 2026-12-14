package com.fyrepay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.commands.Commands;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Mod(value = "fyrepay", dist = Dist.CLIENT)
public class FyrePay {
    // Payment messages this looks for. Change these if Fyre SMP words it differently.
    private static final Pattern[] PATTERNS = {
        // "$500 has been received from Steve."
        Pattern.compile("^\\$(?<amount>[\\d,.]+[KMBkmb]?) has been received from (?<name>\\.?\\w+)"),
        // "Steve paid you $500."  /  "Steve has paid you $500"
        Pattern.compile("^(?<name>\\.?\\w+) (?:has )?(?:paid|sent) you \\$?(?<amount>[\\d,.]+[KMBkmb]?)"),
        // "You received $500 from Steve"
        Pattern.compile("^You (?:have )?received \\$?(?<amount>[\\d,.]+[KMBkmb]?) from (?<name>\\.?\\w+)")
    };

    private static final int[] COLORS = {0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x55FFFF, 0xFF55FF};
    private static final long LENGTH_MS = 4000;

    private final Random random = new Random();
    private final float[][] coins = new float[90][4]; // x, start height, speed, color
    private String name = "";
    private String amount = "";
    private long start = -LENGTH_MS;

    public FyrePay() {
        // Only server messages, not player chat, so typing a fake message won't trigger it
        NeoForge.EVENT_BUS.addListener((ClientChatReceivedEvent.System event) -> {
            if (event.isOverlay()) return;
            String text = event.getMessage().getString().replaceAll("§.", "").trim();
            for (Pattern pattern : PATTERNS) {
                Matcher m = pattern.matcher(text);
                if (m.find()) {
                    play(m.group("name"), m.group("amount").replaceAll("[.,]$", ""));
                    return;
                }
            }
        });

        // Type /testpay to preview it
        NeoForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) ->
            event.getDispatcher().register(Commands.literal("testpay").executes(context -> {
                play("Farex", "1,000,000");
                return 1;
            })));

        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post event) -> render(event.getGuiGraphics()));
    }

    private void play(String payer, String money) {
        name = payer;
        amount = money;
        start = System.currentTimeMillis();
        for (float[] c : coins) {
            c[0] = random.nextFloat();
            c[1] = random.nextFloat();
            c[2] = 0.6f + random.nextFloat();
            c[3] = random.nextInt(COLORS.length);
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.playSound(SoundEvents.PLAYER_LEVELUP, 1f, 1f);
            client.player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
    }

    private void render(GuiGraphicsExtractor g) {
        long age = System.currentTimeMillis() - start;
        if (age >= LENGTH_MS) return;

        int w = g.guiWidth();
        int h = g.guiHeight();
        float t = age / 1000f;
        float fade = Math.min(1f, (LENGTH_MS - age) / 800f);
        int alpha = (int) (255 * fade);
        int rainbow = COLORS[(int) (age / 120 % COLORS.length)];

        // Gold flash at the start
        if (age < 500) {
            int flash = (int) (120 * (1 - age / 500f));
            g.fill(0, 0, w, h, (flash << 24) | 0xFFD700);
        }

        // Flashing screen border
        int edge = (alpha << 24) | rainbow;
        g.fill(0, 0, w, 4, edge);
        g.fill(0, h - 4, w, h, edge);
        g.fill(0, 4, 4, h - 4, edge);
        g.fill(w - 4, 4, w, h - 4, edge);

        // Falling money confetti
        for (float[] c : coins) {
            int x = (int) (c[0] * w);
            int y = (int) ((t * c[2] * 0.6f - c[1]) * h);
            if (y < -6 || y > h) continue;
            g.fill(x, y, x + 3, y + 6, (alpha << 24) | COLORS[(int) c[3]]);
        }

        // Text that bounces in
        if (alpha < 8) return;
        float p = Math.min(1f, age / 400f) - 1;
        float pop = 1 + p * p * (2.7f * p + 1.7f);
        drawBig(g, "+$" + amount, w / 2f, h * 0.28f, 4f * pop, (alpha << 24) | 0x55FF55);
        drawBig(g, name + " paid you!", w / 2f, h * 0.28f + 30, 2f * pop, (alpha << 24) | rainbow);
    }

    private void drawBig(GuiGraphicsExtractor g, String text, float x, float y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.centeredText(Minecraft.getInstance().font, text, 0, -4, color);
        g.pose().popMatrix();
    }
}
