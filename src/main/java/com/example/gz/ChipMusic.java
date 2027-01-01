package com.example.gz;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

// зацикленный слой мелодии, громкость плавно идёт к нужной
class ChipMusic extends AbstractTickableSoundInstance {
    float target;
    float speed = 1f;

    ChipMusic(SoundEvent sound, float start) {
        super(sound, SoundSource.MUSIC, RandomSource.create());
        looping = true;
        delay = 0;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
        volume = start;
        target = start;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        pitch += Math.clamp(speed - pitch, -0.003f, 0.003f);
        volume += Math.max(-0.03f, Math.min(0.03f, target - volume));
    }

    void end() {
        stop();
    }
}
