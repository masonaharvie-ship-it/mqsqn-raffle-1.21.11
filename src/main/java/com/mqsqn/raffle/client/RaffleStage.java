package com.mqsqn.raffle.client;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The big centre-of-screen show that plays once the countdown is over. */
final class RaffleStage {
    private static long startedAt;
    private static boolean showing;

    private RaffleStage() {}

    static boolean active() {
        RaffleManager m = RaffleManager.INSTANCE;
        RaffleManager.State st = m.state();
        boolean on = st == RaffleManager.State.SPINNING || st == RaffleManager.State.ELIMINATING
                || (st == RaffleManager.State.ENDED && m.winner() != null
                && System.currentTimeMillis() - m.endedAtMs() < RaffleConfig.winnerSeconds * 1000L);
        if (on && !showing) startedAt = System.currentTimeMillis();
        showing = on;
        return on;
    }

    static void render(GuiGraphicsExtractor g, Font font) {
        RaffleManager m = RaffleManager.INSTANCE;
        if (m.state() == RaffleManager.State.ENDED && m.winner() != null) {
            winner(g, font, m);
            return;
        }
        float in = RaffleConfig.animations ? Math.min(1f, (System.currentTimeMillis() - startedAt) / 450f) : 1f;
        float pop = 1f + 2.7f * (float) Math.pow(in - 1, 3) + 1.7f * (float) Math.pow(in - 1, 2); // small overshoot

        g.fill(0, 0, g.guiWidth(), g.guiHeight(), Ui.fade(Ui.alpha(0, (int) (130 * in))));
        g.pose().pushMatrix();
        boolean wheel = m.state() == RaffleManager.State.SPINNING && m.mode() == RaffleManager.Mode.WHEEL;
        int half = wheel ? 120 : 100;
        float size = Math.min(RaffleConfig.hudScale, Math.min(g.guiWidth() / 264f, g.guiHeight() / (half * 2 + 4f)));
        float px = g.guiWidth() / 2f;
        float py = g.guiHeight() / 2f;
        g.pose().translate(px, py);
        g.pose().scale(pop * size, pop * size);
        Ui.rounded(g, -130, -half, 260, half * 2, Ui.BG);
        Ui.border(g, -130, -half, 260, half * 2, Ui.alpha(Ui.ACCENT, 180));
        Ui.flow(g, -126, -half, 252, 2);
        Ui.centered(g, font, (m.isTest() ? "TEST  -  " : "") + Ui.fit(font, m.prize(), 180), 0, -half + 10, Ui.GRAY);

        if (m.state() == RaffleManager.State.SPINNING) {
            if (m.mode() == RaffleManager.Mode.RACE) race(g, font, m);
            else if (m.mode() == RaffleManager.Mode.SLOTS) reel(g, font, m);
            else if (m.mode() == RaffleManager.Mode.WHEEL) {
                wheel(g, font, m);
            } else shuffle(g, font, m);
        } else if (m.state() == RaffleManager.State.ELIMINATING) {
            lastStanding(g, font, m);
        }
        g.pose().popMatrix();
    }

    private static void race(GuiGraphicsExtractor g, Font font, RaffleManager m) {
        Ui.big(g, font, "HORSE RACE", 0, -74, 1.5f, Ui.ACCENT);
        List<RaffleManager.Entrant> racers = m.racers();
        float p = m.spinProgress();
        int[] colors = {Ui.ACCENT, Ui.CYAN, Ui.YELLOW, Ui.GREEN, Ui.RED, Ui.WHITE, 0xFFFF8F5A, 0xFF4D9DFF};
        int lead = 0;
        for (int i = 0; i < racers.size(); i++) {
            int y = -56 + i * 18;
            Ui.rounded(g, -122, y, 236, 16, Ui.PANEL_LIGHT);
            float run = m.horsePosition(i, p);
            if (run > m.horsePosition(lead, p)) lead = i;
            Ui.text(g, font, Ui.fit(font, racers.get(i).display(), 66), -118, y + 4, colors[i]);
            boolean stride = p < 0.92f && (System.currentTimeMillis() / 110 + i) % 2 == 0;
            horse(g, -24 + (int) (run * 132), y + 2, colors[i], stride);
        }
        for (int y = -56; y < 86; y += 4) g.fill(108, y, 111, y + 2, Ui.WHITE); // finish line
        if (!racers.isEmpty()) {
            Ui.centered(g, font, Ui.fit(font, "In front: " + racers.get(lead).display(), 220), 0, 90, Ui.WHITE);
        }
    }

    /** A small pixel horse and rider; (x, y) is the nose position and the top of the lane. */
    private static void horse(GuiGraphicsExtractor g, int x, int y, int shirt, boolean stride) {
        int coat = 0xFF8B5A2B, dark = 0xFF3E2712;
        g.fill(x - 18, y + 5, x - 5, y + 9, coat);            // body
        g.fill(x - 7, y + 2, x - 4, y + 7, coat);             // neck
        g.fill(x - 6, y + 1, x, y + 4, coat);                 // head
        g.fill(x - 8, y + 2, x - 7, y + 6, dark);             // mane
        g.fill(x - 21, y + 5, x - 18, y + 7, dark);           // tail
        int kick = stride ? 2 : 0;
        g.fill(x - 17 - kick, y + 9, x - 15 - kick, y + 12, dark);
        g.fill(x - 13 + kick, y + 9, x - 11 + kick, y + 12, dark);
        g.fill(x - 8 + kick, y + 9, x - 6 + kick, y + 12, dark);
        g.fill(x - 13, y + 1, x - 9, y + 5, shirt);           // rider
        g.fill(x - 12, y - 2, x - 9, y + 1, 0xFFE0AC80);      // rider's head
    }

    private static void wheel(GuiGraphicsExtractor g, Font font, RaffleManager m) {
        int cy = -8, r = 80;
        boolean moving = RaffleConfig.animations;
        long step = moving ? System.currentTimeMillis() / 160 : 0;
        // ring of chasing lights around the rim
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16;
            int x = (int) Math.round(Math.cos(a) * (r + 6)), y = cy + (int) Math.round(Math.sin(a) * (r + 6));
            boolean lit = (i + step) % 4 < 2;
            if (lit) Ui.rounded(g, x - 4, y - 4, 8, 8, Ui.alpha(Ui.YELLOW, 70));
            Ui.rounded(g, x - 2, y - 2, 4, 4, lit ? Ui.YELLOW : Ui.alpha(Ui.WHITE, 90));
        }
        RaffleHud.drawWheel(g, 0, cy, r, m.wheelSize(), m.wheelRotation());
        RaffleHud.wheelNames(g, font, 0, cy, r, m.wheelRotation());
        RaffleManager.Entrant c = m.spinCurrent();
        if (c != null) {
            Ui.rounded(g, -90, 92, 180, 22, Ui.PANEL_LIGHT);
            Ui.border(g, -90, 92, 180, 22, Ui.YELLOW);
            Ui.big(g, font, Ui.fit(font, c.display(), 108), 0, 96, 1.6f, Ui.WHITE);
        }
    }

    private static void shuffle(GuiGraphicsExtractor g, Font font, RaffleManager m) {
        RaffleManager.Entrant c = m.spinCurrent();
        if (c == null) return;
        Ui.centered(g, font, "Picking from " + m.entrantCount(), 0, -50, Ui.CYAN);
        Ui.rounded(g, -115, -24, 230, 48, Ui.PANEL_LIGHT);
        Ui.big(g, font, Ui.fit(font, c.display(), 100), 0, -9, 2.2f, Ui.WHITE);
        g.fill(-100, 40, -100 + (int) (200 * m.spinProgress()), 43, Ui.ACCENT);
    }

    private static void reel(GuiGraphicsExtractor g, Font font, RaffleManager m) {
        Ui.big(g, font, "SLOT MACHINE", 0, -68, 1.5f, Ui.ACCENT);
        double pos = m.reelPosition();
        int base = (int) Math.floor(pos);
        Ui.rounded(g, -90, -44, 180, 128, Ui.PANEL_LIGHT);
        for (int i = -2; i <= 3; i++) {
            int y = 16 + (int) ((i - (pos - base - 0.5)) * 30);
            if (y < -38 || y > 70) continue;
            boolean middle = Math.abs(y - 16) < 15;
            int a = Math.max(60, 255 - Math.abs(y - 16) * 4);
            String name = Ui.fit(font, m.reelName(base + i).display(), middle ? 105 : 160);
            Ui.big(g, font, name, 0, middle ? y - 2 : y, middle ? 1.6f : 1f, Ui.alpha(Ui.WHITE, a));
        }
        Ui.border(g, -90, 4, 180, 32, Ui.ACCENT);
    }

    private static void lastStanding(GuiGraphicsExtractor g, Font font, RaffleManager m) {
        List<RaffleManager.Entrant> all = m.allEntrants();
        // with a big crowd only the people still in are listed
        if (all.size() > 24) all.removeIf(e -> !m.stillIn(e));
        Ui.centered(g, font, m.remainingCount() + " LEFT", 0, -76, Ui.CYAN);
        g.fill(-100, -66, 100, -64, Ui.PANEL_LIGHT);
        g.fill(-100, -66, -100 + (int) (200 * m.eliminationProgress()), -64, Ui.RED);
        // center the block of names, including a partly filled last row
        int shown = Math.min(24, all.size());
        int rows = (shown + 2) / 3;
        int startY = 14 - (rows * 19 - 2) / 2;
        for (int i = 0; i < shown; i++) {
            RaffleManager.Entrant e = all.get(i);
            boolean alive = m.stillIn(e);
            int inRow = Math.min(3, shown - (i / 3) * 3);
            int x = -(inRow * 82 - 2) / 2 + (i % 3) * 82, y = startY + (i / 3) * 19;
            Ui.rounded(g, x, y, 80, 17, alive ? Ui.PANEL_LIGHT : Ui.nested(0x60501820));
            Ui.centered(g, font, Ui.fit(font, e.display(), 74), x + 40, y + 5, alive ? Ui.WHITE : 0x80FF6B6B);
        }
    }

    private static void winner(GuiGraphicsExtractor g, Font font, RaffleManager m) {
        double t = (System.currentTimeMillis() - m.endedAtMs()) / 1000.0;
        RaffleManager.Entrant w = m.winner();
        List<WinCard.Line> lines = new java.util.ArrayList<>();
        lines.add(new WinCard.Line(w.display(), Ui.WHITE, 2.8f));
        lines.add(new WinCard.Line(w.handle(), Ui.GRAY, 1f));
        List<RaffleManager.Entrant> won = m.winners();
        if (won.size() > 1) {
            String names = "All winners: " + String.join(", ", won.stream().map(RaffleManager.Entrant::display).toList());
            for (String line : Ui.wrap(font, names, 220, 4)) lines.add(new WinCard.Line(line, Ui.CYAN, 1f));
        }
        lines.add(new WinCard.Line((m.isTest() ? "TEST  -  " : "") + "Prize: " + m.prize(), Ui.YELLOW, 1f));
        WinCard.render(g, font, "WINNER!", lines, t, true);
    }
}
