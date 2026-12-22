package com.mqsqn.raffle.client;

import java.util.List;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** The win popup and its celebration: fireworks, confetti rain, flashing border and fanfare. */
final class WinCard {
    record Line(String text, int color, float scale) {}

    private static long lastFrame;
    private static double lastT;
    private static int burstsHeard;

    private WinCard() {}

    /** @param t seconds since the win; @param party false for round results and time-outs */
    static void render(GuiGraphicsExtractor g, Font font, String title, List<Line> lines, double t, boolean party) {
        render(g, font, title, lines, t, party, 0.5f, 0.5f);
    }

    static void render(GuiGraphicsExtractor g, Font font, String title, List<Line> lines, double t, boolean party,
                       float centerX, float centerY) {
        boolean moving = RaffleConfig.animations;
        int sw = g.guiWidth(), sh = g.guiHeight();
        if (party) sounds(t);

        // fit the card to its contents
        int w = Math.max(150, Ui.width(font, title) * 2);
        int h = 8 + 18 + 4;
        for (Line l : lines) {
            w = Math.max(w, Math.min(220, (int) (Ui.width(font, l.text()) * l.scale())));
            h += (int) Math.ceil(8 * l.scale()) + 4;
        }
        w += 20;
        h += 4;

        float fit = Math.min(RaffleConfig.hudScale, Math.min(sw / (float) w, sh / (float) h));
        int left = RaffleHud.place(centerX, sw, w * fit);
        int top = RaffleHud.place(centerY, sh, h * fit);

        if (party) {
            g.fill(0, 0, sw, sh, Ui.fade(0x60000000));
            if (moving && t < 0.35) g.fill(0, 0, sw, sh, Ui.alpha(Ui.WHITE, (int) (150 * (1 - t / 0.35))));
            if (moving) fireworks(g, t, sw, sh);
        }

        float grow = moving ? (float) Math.min(1.0, t / 0.35) : 1f;
        float pop = 1f + 2.7f * (float) Math.pow(grow - 1, 3) + 1.7f * (float) Math.pow(grow - 1, 2);
        int glow = Ui.mix(Ui.ACCENT, Ui.YELLOW, moving ? (float) (0.5 + 0.5 * Math.sin(t * 7)) : 0f);

        g.pose().pushMatrix();
        g.pose().translate(left + w * fit / 2f, top + h * fit / 2f);
        g.pose().scale(fit * pop, fit * pop);
        g.pose().translate(-w / 2f, -h / 2f);
        if (party) {
            for (int i = 3; i >= 1; i--) Ui.rounded(g, -i * 3, -i * 3, w + i * 6, h + i * 6, Ui.alpha(glow, 28));
        }
        Ui.rounded(g, 0, 0, w, h, Ui.BG);
        Ui.border(g, 0, 0, w, h, glow);
        Ui.flow(g, 4, 0, w - 8, 2);
        Ui.big(g, font, title, w / 2, 8, 2f, glow);
        int y = 30;
        for (Line l : lines) {
            float scale = Math.min(l.scale(), (w - 16) / (float) Math.max(1, Ui.width(font, l.text())));
            Ui.big(g, font, l.text(), w / 2, y, scale, l.color());
            y += (int) Math.ceil(8 * l.scale()) + 4;
        }
        g.pose().popMatrix();

        if (party && moving && RaffleConfig.confetti) rain(g, t, sw, sh);
    }

    private static void fireworks(GuiGraphicsExtractor g, double t, int sw, int sh) {
        int[] colors = {Ui.ACCENT, Ui.CYAN, Ui.YELLOW, Ui.GREEN, Ui.WHITE};
        for (int burst = (int) Math.max(0, t / 0.45 - 3); burst <= (int) (t / 0.45); burst++) {
            double age = t - burst * 0.45;
            if (age < 0 || age > 1.4) continue;
            int cx = (int) (sw * (0.1 + 0.8 * ((burst * 0.618) % 1.0)));
            int cy = (int) (sh * (0.12 + 0.45 * ((burst * 0.377) % 1.0)));
            int color = Ui.alpha(colors[burst % colors.length], (int) (255 * (1 - age / 1.4)));
            for (int i = 0; i < 36; i++) {
                double a = i * Math.PI / 18, reach = (i % 2 == 0 ? 70 : 45) * (1 - Math.exp(-3 * age));
                int x = cx + (int) (Math.cos(a) * reach);
                int y = cy + (int) (Math.sin(a) * reach + 18 * age * age);
                g.fill(x, y, x + 2, y + 2, color);
            }
        }
    }

    private static void rain(GuiGraphicsExtractor g, double t, int sw, int sh) {
        int[] colors = {Ui.ACCENT, Ui.CYAN, Ui.YELLOW, Ui.GREEN, Ui.WHITE};
        for (int i = 0; i < 180; i++) {
            double fall = 50 + (i * 37 % 90);
            double y = t * fall - (i * 53 % sh);
            if (y < 0) continue;
            int x = (int) ((i * 97 % Math.max(1, sw)) + Math.sin(t * 3 + i) * 8);
            int py = (int) (y % (sh + 10));
            int wide = 1 + (int) Math.abs(Math.sin(t * 6 + i) * 3); // tumbling
            g.fill(x, py, x + wide, py + 4, colors[i % colors.length]);
        }
    }

    /** Fanfare once per win, then a few firework pops. */
    private static void sounds(double t) {
        long now = System.currentTimeMillis();
        boolean fresh = now - lastFrame > 500 || t < lastT;
        lastFrame = now;
        lastT = t;
        if (fresh) burstsHeard = 0;
        if (!RaffleConfig.sounds) return;
        var player = Minecraft.getInstance().getSoundManager();
        if (fresh && t < 1) player.play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f));
        int due = Math.min(6, (int) (t / 0.6));
        if (due > burstsHeard) {
            burstsHeard = due;
            player.play(SimpleSoundInstance.forUI(SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.9f + 0.05f * due));
        }
    }
}
