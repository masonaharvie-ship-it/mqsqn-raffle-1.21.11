package com.mqsqn.raffle.client;

import java.util.ArrayList;
import java.util.List;

/** Every giveaway mode in one list, plus the single place that starts and stops them. */
final class Modes {
    /** Exactly one of draw and game is set. */
    record Info(String name, String description, RaffleManager.Mode draw, GameType game) {}

    static final List<Info> ALL = new ArrayList<>();

    static {
        draw("Raffle", "Type the entry word, one random winner.", RaffleManager.Mode.RANDOM);
        draw("Wheel", "Entrants spin on a wheel.", RaffleManager.Mode.WHEEL);
        draw("Slot Machine", "Three reels stop on the winner.", RaffleManager.Mode.SLOTS);
        draw("Last One Standing", "Knocked out until one is left.", RaffleManager.Mode.LAST_STANDING);
        draw("Horse Race", "Entrants ride horses to the finish.", RaffleManager.Mode.RACE);
        draw("Random Winner", "Join with the entry word, then one is drawn.", RaffleManager.Mode.DRAW);
        game(GameType.NUMBER, GameType.SCRAMBLE, GameType.MATH, GameType.TYPE_RACE,
                GameType.REACTION, GameType.LUCKY, GameType.CHATTER, GameType.TRIVIA, GameType.MUSIC,
                GameType.SPORTS, GameType.CUSTOM);
    }

    private Modes() {}

    private static void draw(String name, String description, RaffleManager.Mode mode) {
        ALL.add(new Info(name, description, mode, null));
    }

    private static void game(GameType... games) {
        for (GameType g : games) ALL.add(new Info(g.label, g.description, null, g));
    }

    static Info selected() {
        String name = "Name Race".equals(RaffleConfig.selectedMode) ? "Horse Race" : RaffleConfig.selectedMode;
        return ALL.stream().filter(i -> i.name().equals(name)).findFirst().orElse(ALL.get(0));
    }

    static void select(Info info) {
        RaffleConfig.selectedMode = info.name();
        if (info.game() != null) RaffleConfig.games.selected = info.game();
        else if (info.draw() != null) RaffleConfig.mode = info.draw();
        RaffleConfig.save();
    }

    /** The mode in progress, or null. */
    static Info running() {
        String joining = RaffleManager.INSTANCE.joiningGame();
        if (joining != null) return ALL.stream().filter(i -> i.name().equals(joining)).findFirst().orElse(null);
        boolean draw = RaffleManager.INSTANCE.busy();
        boolean game = GameManager.INSTANCE.busy();
        if (!draw && !game) return null;
        return ALL.stream().filter(i -> draw ? i.draw() == RaffleManager.INSTANCE.mode() : i.game() == GameManager.INSTANCE.type())
                .findFirst().orElse(null);
    }

    /** Returns null on success, otherwise why the mode could not start. */
    static String start(Info info, boolean test) {
        RaffleManager raffle = RaffleManager.INSTANCE;
        GameManager games = GameManager.INSTANCE;
        Info busy = running();
        if (busy != null) return "Stop " + busy.name() + " first.";
        if (RaffleConfig.prize.isBlank()) return "Type a prize on the Giveaway tab.";
        // every mode opens entries first: entry word plus countdown
        if (!RaffleConfig.validKeyword(RaffleConfig.keyword)) return "Entry word: letters and numbers only.";
        GameType game = info.game();
        if (game != null) {
            String problem = GameManager.check(game, RaffleConfig.games, test);
            if (problem != null) return problem;
        }
        games.stop();
        String prize = RaffleConfig.prize;
        RaffleManager.Mode mode = game == null ? info.draw() : RaffleManager.Mode.RANDOM;
        if (test) raffle.startTest(prize, RaffleConfig.keyword, mode);
        else raffle.start(RaffleConfig.durationSeconds * 1000L, prize, RaffleConfig.keyword, mode);
        if (game != null) {
            raffle.joinThen(info.name(), () -> {
                if (raffle.entrantCount() == 0) {
                    games.announcer.accept("[Raffle] " + info.name() + ": nobody joined, so it did not start.");
                    return;
                }
                String problem = games.start(game, RaffleConfig.games, prize,
                        raffle::isEntrant, test, System.currentTimeMillis());
                if (problem != null) games.announcer.accept("[Raffle] " + problem);
            });
        }
        RaffleConfig.showHud = true;
        RaffleConfig.save();
        return null;
    }

    /** Ends whatever is running or showing. Entrants are kept. */
    static void stop() {
        RaffleManager.INSTANCE.halt();
        GameManager.INSTANCE.stop();
    }

    /** Stop, then forget entrants and past winners. */
    static void reset() {
        stop();
        RaffleManager.INSTANCE.cancel();
        GameManager.INSTANCE.resetWinners();
    }
}
