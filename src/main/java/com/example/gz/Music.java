package com.example.gz;

import net.minecraft.client.Minecraft;

// три темы по четыре слоя: чем выше комбо, тем больше слоёв слышно
final class Music {
    static final String[] NAMES = {"Гроза", "Погоня", "Пепел"};
    static int track;
    static boolean paused;

    private static final int[] FROM = {0, 5, 15, 30}; // с какого комбо вступает слой
    private static ChipMusic[] layers;
    private static int wait;

    private Music() {}

    static void stop(Minecraft mc) {
        if (layers == null) return;
        for (ChipMusic layer : layers) {
            layer.end();
            mc.getSoundManager().stop(layer);
        }
        layers = null;
    }

    static void next(Minecraft mc) {
        stop(mc);
        track = (track + 1) % NAMES.length;
        wait = 0;
    }

    static void tick(Minecraft mc) {
        if (GzHud.state.get(0) != 1) {
            stop(mc);
            return;
        }
        mc.getMusicManager().stopPlaying();
        if (paused) {
            stop(mc);
            return;
        }
        int combo = GzHud.state.get(5);
        // бой с боссом и события подстёгивают музыку и без комбо
        if (GzHud.state.get(4) < 0) combo += 10;
        else if (GzHud.state.get(7) != 0) combo += 4;

        if (wait > 0) wait--;
        boolean broken = false;
        if (layers != null && wait == 0) {
            for (ChipMusic layer : layers) broken |= !mc.getSoundManager().isActive(layer);
        }
        if (layers == null || broken) {
            if (wait > 0) return;
            stop(mc);
            layers = new ChipMusic[4];
            for (int i = 0; i < 4; i++) {
                layers[i] = new ChipMusic(Gz.MUSIC.get(track * 4 + i).get(), combo >= FROM[i] ? 0.7f : 0);
            }
            for (ChipMusic layer : layers) mc.getSoundManager().play(layer);
            wait = 40;
        }
        float intensity = Math.min(1f, combo / 80f);
        for (int i = 0; i < 4; i++) {
            float fade = i == 0 ? 1f : Math.clamp((combo - FROM[i] + 1) / 5f, 0f, 1f);
            layers[i].target = (0.58f + 0.16f * intensity) * fade;
            layers[i].speed = 0.94f + 0.24f * intensity;
        }
    }
}
