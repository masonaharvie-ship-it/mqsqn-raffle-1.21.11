package com.mqsqn.raffle.client;

import java.util.Random;

/**
 * Random speeds for each horse, decided when the race starts. The winner is drawn fairly first;
 * the path there surges and fades, so whoever leads early often loses.
 */
final class HorseRace {
    private static final int STEPS = 8;
    private static final float FINISH_AT = 0.92f; // the winner crosses here, then the field holds

    private final float[][] path;

    HorseRace(Random random, int horses, int winner) {
        path = new float[horses][STEPS + 1];
        for (int h = 0; h < horses; h++) {
            float end = h == winner ? 1f : 0.88f + random.nextFloat() * 0.09f;
            for (int k = 1; k < STEPS; k++) {
                float x = end * k / STEPS + (random.nextFloat() - 0.5f) * 0.18f;
                x = Math.max(x, path[h][k - 1] + 0.02f); // horses never run backwards
                path[h][k] = Math.min(x, end - 0.02f * (STEPS - k));
            }
            path[h][STEPS] = end;
        }
    }

    float position(int horse, float progress) {
        float at = Math.max(0f, Math.min(1f, progress / FINISH_AT)) * STEPS;
        int k = Math.min(STEPS - 1, (int) at);
        return path[horse][k] + (path[horse][k + 1] - path[horse][k]) * (at - k);
    }
}
