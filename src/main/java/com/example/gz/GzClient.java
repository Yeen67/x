package com.example.gz;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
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
    private static final KeyMapping ABILITY =
            new KeyMapping("key.gz.ability", InputConstants.KEY_R, KeyMapping.Category.MOVEMENT);
    private static final KeyMapping UPGRADE =
            new KeyMapping("key.gz.upgrade", InputConstants.KEY_G, KeyMapping.Category.MOVEMENT);
    private static final KeyMapping SHELTER =
            new KeyMapping("key.gz.dome", InputConstants.KEY_H, KeyMapping.Category.MOVEMENT);
    private static final KeyMapping DASH =
            new KeyMapping("key.gz.dash", InputConstants.KEY_V, KeyMapping.Category.MOVEMENT);

    private int state; // 0 ничего, 1 подкат, 2 удар вниз
    private double speed, dirX, dirZ, lastY;
    private boolean momentum, wasSlide, wasJump, wasGround = true;
    private int airJumps;
    static int charges = 2, maxCharges = 2;
    private int recharge;

    public GzClient(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(SLIDE);
            e.register(DASH);
            e.register(ABILITY);
            e.register(UPGRADE);
            e.register(SHELTER);
        });
        NeoForge.EVENT_BUS.addListener(this::tick);

        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> {
            e.register(ItemsPayload.TYPE, (payload, context) -> items = payload.counts());
            e.register(StatePayload.TYPE, (payload, context) -> GzHud.state = payload.counts());
            e.register(ChoicePayload.TYPE, (payload, context) ->
                    Minecraft.getInstance().gui.setScreen(
                    payload.counts().isEmpty() ? new ClassScreen()
                    : payload.counts().get(0) == -2 ? new TradeScreen(payload.counts())
                    : payload.counts().get(0) < 0 ? new UpgradeScreen(payload.counts())
                    : new ChoiceScreen(payload.counts())));
        });

        GzHud.register(modBus);
    }

    static List<Integer> items = List.of();

    private ChipMusic calm, battle;
    private int musicWait;

    private void stopMusic(Minecraft mc) {
        if (calm == null) return;
        calm.end();
        battle.end();
        mc.getSoundManager().stop(calm);
        mc.getSoundManager().stop(battle);
        calm = null;
        battle = null;
    }

    // обе дорожки играют одновременно, в бою плавно выходит вперёд боевая
    private void music(Minecraft mc) {
        if (GzHud.state.get(0) != 1) {
            stopMusic(mc);
            return;
        }
        mc.getMusicManager().stopPlaying();
        boolean fight = GzHud.state.get(4) < 0 || GzHud.state.get(7) != 0 || GzHud.state.get(5) >= 10;
        if (musicWait > 0) musicWait--;
        if (calm == null || musicWait == 0
                && (!mc.getSoundManager().isActive(calm) || !mc.getSoundManager().isActive(battle))) {
            stopMusic(mc);
            calm = new ChipMusic(Gz.MUSIC_CALM.get(), fight ? 0 : 0.6f);
            battle = new ChipMusic(Gz.MUSIC_BATTLE.get(), fight ? 0.7f : 0);
            mc.getSoundManager().play(calm);
            mc.getSoundManager().play(battle);
            musicWait = 40;
        }
        calm.target = fight ? 0 : 0.6f;
        battle.target = fight ? 0.7f : 0;
    }
    private static int count(LocalPlayer p, Item item) {
        int id = Gz.index(item);
        return id >= 0 && id < items.size() ? items.get(id) : 0;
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
            stopMusic(mc);
            GzHud.state = GzHud.IDLE;
            state = 0;
            momentum = false;
            return;
        }
        if (mc.isPaused()) return;
        music(mc);

        if (p.isSpectator() || p.getAbilities().flying || p.isInWater() || p.isPassenger() || !p.isAlive()) {
            setState(p, 0);
            momentum = false;
            return;
        }

        // прыжки в воздухе
        boolean jump = mc.options.keyJump.isDown();
        if (p.onGround()) airJumps = count(p, Gz.FEATHER.get());
        else if (jump && !wasJump && !wasGround && airJumps > 0) {
            airJumps--;
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, 0.55, v.z);
            ClientPacketDistributor.sendToServer(new MovePayload(42));
        }
        wasJump = jump;
        wasGround = p.onGround();

        boolean down = SLIDE.isDown();
        boolean pressed = down && !wasSlide;
        wasSlide = down;

        // рывок
        int max = 2 + count(p, Gz.SCARF.get()) + (GzHud.state.get(16) == 1 ? 1 : 0);
        maxCharges = max;
        while (UPGRADE.consumeClick()) ClientPacketDistributor.sendToServer(new MovePayload(41));
        while (SHELTER.consumeClick()) ClientPacketDistributor.sendToServer(new MovePayload(43));
        while (ABILITY.consumeClick()) ClientPacketDistributor.sendToServer(new MovePayload(40));
        if (charges < max && ++recharge >= 40 * Math.max(0.4, 1 - 0.1 * count(p, Gz.FLYWHEEL.get()))) {
            charges++;
            recharge = 0;
        }
        boolean dashKey = false;
        while (DASH.consumeClick()) dashKey = true;
        if (dashKey && charges > 0) {
            charges--;
            Vec3 look = p.getLookAngle();
            Vec3 forward = new Vec3(look.x, 0, look.z).normalize();
            Vec3 left = new Vec3(forward.z, 0, -forward.x);
            int ahead = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
            int side = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
            Vec3 wish = forward.scale(ahead).add(left.scale(side));
            Vec3 dir = wish.lengthSqr() < 0.01 ? forward : wish.normalize();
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
            else speed -= 0.014 / (1 + count(p, Gz.HEEL.get()));
            lastY = p.getY();
            speed = Math.min(speed, 1.4 + 0.15 * count(p, Gz.HEEL.get()));
            // на хорошей скорости подкат взбирается по стене из блоков
            boolean climbing = p.horizontalCollision && down && speed > 0.75;
            if (climbing) {
                speed -= 0.04;
                p.setDeltaMovement(dirX * speed, 0.45, dirZ * speed);
                return;
            }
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
