package com.example.gz;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "gz", dist = Dist.CLIENT)
public class GzClient {
    private static final KeyMapping SLIDE =
            new KeyMapping("key.gz.slide", InputConstants.KEY_C, KeyMapping.Category.MOVEMENT);
    private static final KeyMapping DASH =
            new KeyMapping("key.gz.dash", InputConstants.KEY_V, KeyMapping.Category.MOVEMENT);

    private int state; // 0 ничего, 1 подкат, 2 удар вниз
    private double speed, dirX, dirZ, lastY;
    private boolean momentum, wasSlide;
    private int charges = 2, recharge;

    public GzClient(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(SLIDE);
            e.register(DASH);
        });
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private static int count(LocalPlayer p, Item item) {
        int total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            var stack = p.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private void setState(LocalPlayer p, int next) {
        if (state == next) return;
        state = next;
        p.setForcedPose(next == 1 ? Pose.SWIMMING : null);
        ClientPacketDistributor.sendToServer(new MovePayload(next));
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) {
            state = 0;
            momentum = false;
            return;
        }
        if (mc.isPaused()) return;

        if (p.isSpectator() || p.getAbilities().flying || p.isInWater() || p.isPassenger() || !p.isAlive()) {
            setState(p, 0);
            momentum = false;
            return;
        }

        boolean down = SLIDE.isDown();
        boolean pressed = down && !wasSlide;
        wasSlide = down;

        // рывок
        int max = 2 + count(p, Gz.SCARF.get());
        if (charges < max && ++recharge >= 40) {
            charges++;
            recharge = 0;
        }
        while (DASH.consumeClick()) {
            if (charges <= 0) continue;
            charges--;
            Vec3 look = p.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
            p.setDeltaMovement(flat.x * 1.1, Math.max(p.getDeltaMovement().y, 0.1), flat.z * 1.1);
            dirX = flat.x;
            dirZ = flat.z;
            speed = 0.7;
            momentum = true;
            return;
        }

        if (pressed && p.onGround()) {
            Vec3 v = p.getDeltaMovement();
            Vec3 look = p.getLookAngle();
            double current = Math.hypot(v.x, v.z);
            Vec3 dir = current > 0.08
                    ? new Vec3(v.x, 0, v.z).normalize()
                    : new Vec3(look.x, 0, look.z).normalize();
            dirX = dir.x;
            dirZ = dir.z;
            speed = Math.max(current, 0.6 + 0.1 * count(p, Gz.HEEL.get()));
            lastY = p.getY();
            momentum = false;
            setState(p, 1);
        } else if (pressed && !p.onGround()) {
            momentum = false;
            setState(p, 2);
        }

        if (state == 2) {
            p.setDeltaMovement(0, -1.6, 0);
            if (p.onGround()) setState(p, 0);
            return;
        }

        if (state == 1) {
            boolean jumped = mc.options.keyJump.isDown();
            if (jumped) {
                p.setDeltaMovement(dirX * speed, 0.45, dirZ * speed);
                momentum = true;
                setState(p, 0);
                return;
            }
            // под горку разгоняемся, на ровном медленно тормозим
            if (p.getY() < lastY - 0.01) speed += 0.08;
            else speed -= 0.014 / (1 + count(p, Gz.SOLES.get()));
            lastY = p.getY();
            speed = Math.min(speed, 1.4 + 0.15 * count(p, Gz.HEEL.get()));
            if (!down || speed < 0.2 || p.horizontalCollision) {
                setState(p, 0);
                return;
            }
            p.setDeltaMovement(dirX * speed, p.getDeltaMovement().y, dirZ * speed);
            return;
        }

        // инерция в воздухе после рывка или прыжка из подката
        if (momentum) {
            speed *= 0.98;
            if (p.onGround() && p.getDeltaMovement().y <= 0 || p.horizontalCollision || speed < 0.3) {
                momentum = false;
            } else {
                p.setDeltaMovement(dirX * speed, p.getDeltaMovement().y, dirZ * speed);
            }
        }
    }
}
