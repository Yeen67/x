package com.example.gz;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import java.util.List;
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

        modBus.addListener((RegisterClientPayloadHandlersEvent e) ->
                e.register(ItemsPayload.TYPE, (payload, context) -> items = payload.counts()));

        // панель артефактов вверху экрана
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                Identifier.fromNamespaceAndPath("gz", "artifacts"), (graphics, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            int shown = 0;
            for (int i = 0; i < items.size(); i++) if (items.get(i) > 0) shown++;
            int perRow = 10;
            int slot = 0;
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i) <= 0) continue;
                int row = slot / perRow;
                int inRow = Math.min(perRow, shown - row * perRow);
                int x = graphics.guiWidth() / 2 - inRow * 11 + (slot % perRow) * 22;
                int y = 4 + row * 22;
                graphics.item(new ItemStack(Gz.ARTIFACTS.get(i).get()), x + 3, y);
                if (items.get(i) > 1) graphics.text(mc.font, "x" + items.get(i), x + 11, y + 11, 0xFFFFFFFF);
                slot++;
            }
        }));
    }

    private static List<Integer> items = List.of();
    private final boolean[] held = new boolean[4];
    private final int[] tapped = {-100, -100, -100, -100};
    private int age;

    private static int count(LocalPlayer p, Item item) {
        int id = Gz.index(item);
        return id >= 0 && id < items.size() ? items.get(id) : 0;
    }

    // какая клавиша движения нажата дважды подряд: вперёд, назад, влево, вправо
    private int doubleTap(Minecraft mc) {
        KeyMapping[] keys = {mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight};
        int result = -1;
        age++;
        for (int i = 0; i < 4; i++) {
            boolean down = keys[i].isDown();
            if (down && !held[i]) {
                if (age - tapped[i] <= 6) {
                    result = i;
                    tapped[i] = -100;
                } else {
                    tapped[i] = age;
                }
            }
            held[i] = down;
        }
        return result;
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
        int tap = doubleTap(mc);
        boolean dashKey = false;
        while (DASH.consumeClick()) dashKey = true;
        if ((dashKey || tap >= 0) && charges > 0) {
            charges--;
            Vec3 look = p.getLookAngle();
            Vec3 forward = new Vec3(look.x, 0, look.z).normalize();
            Vec3 left = new Vec3(forward.z, 0, -forward.x);
            Vec3 dir = tap == 1 ? forward.scale(-1) : tap == 2 ? left : tap == 3 ? left.scale(-1) : forward;
            setState(p, 0);
            p.setDeltaMovement(dir.x * 1.1, Math.max(p.getDeltaMovement().y, 0.1), dir.z * 1.1);
            dirX = dir.x;
            dirZ = dir.z;
            speed = 0.7;
            momentum = true;
            ClientPacketDistributor.sendToServer(new MovePayload(3));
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
