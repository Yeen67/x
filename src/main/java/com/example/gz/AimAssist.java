package com.example.gz;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

// в виде из-за плеча мягко ведёт прицел к ближайшему врагу; мышь всегда сильнее
final class AimAssist {
    private static final double RANGE = 20, CONE = 60;
    static List<Integer> ids = List.of();
    static LivingEntity target;
    private static long last, pausedUntil;
    private static float yaw, pitch;

    private AimAssist() {}

    private static boolean active(Minecraft mc) {
        var type = mc.options.getCameraType();
        return mc.player != null && mc.level != null && mc.gui.screen() == null && GzHud.state.get(0) == 1
                && !type.isFirstPerson() && !type.isMirrored();
    }

    // раз в тик выбираем цель: ближайший видимый враг перед игроком
    static void tick(Minecraft mc) {
        target = null;
        if (!active(mc)) return;
        LocalPlayer p = mc.player;
        double best = Double.MAX_VALUE;
        for (int id : ids) {
            Entity e = mc.level.getEntity(id);
            if (!(e instanceof LivingEntity living) || !living.isAlive()) continue;
            double distance = p.distanceTo(living);
            if (distance > RANGE || !p.hasLineOfSight(living)) continue;
            Vec3 to = aimPoint(living).subtract(p.getEyePosition()).normalize();
            double angle = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, to.dot(p.getLookAngle())))));
            if (angle > CONE) continue;
            double score = distance + angle * 0.12;
            if (score < best) {
                best = score;
                target = living;
            }
        }
        if (target != null && p.tickCount % 3 == 0) {
            mc.level.addParticle(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() + 0.35,
                    target.getZ(), 0, -0.05, 0);
        }
    }

    private static Vec3 aimPoint(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() * 0.6, 0);
    }

    // каждый кадр понемногу доворачиваем
    static void frame(Minecraft mc) {
        long now = System.currentTimeMillis();
        float seconds = Math.min((now - last) / 1000f, 0.05f);
        last = now;
        if (!active(mc)) return;
        LocalPlayer p = mc.player;
        // игрок сам повёл мышью - отпускаем цель
        if (Math.abs(Mth.wrapDegrees(p.getYRot() - yaw)) > 0.6f || Math.abs(p.getXRot() - pitch) > 0.6f) {
            pausedUntil = now + 350;
        }
        if (target != null && target.isAlive() && now >= pausedUntil) {
            Vec3 d = aimPoint(target).subtract(p.getEyePosition());
            float wantYaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            float wantPitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            float part = Math.min(1, seconds * 9);
            p.turn(Mth.wrapDegrees(wantYaw - p.getYRot()) * part / 0.15, (wantPitch - p.getXRot()) * part / 0.15);
        }
        yaw = p.getYRot();
        pitch = p.getXRot();
    }
}
