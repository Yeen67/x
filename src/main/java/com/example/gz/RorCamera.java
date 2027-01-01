package com.example.gz;

import java.lang.reflect.Method;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;

// камера из-за правого плеча на время забега; F5 переключает на вид от первого лица и обратно
final class RorCamera {
    private static final float UP = 0.55f, RIGHT = 0.75f, BACK = 4.5f;
    private static boolean active;
    private static Method move;

    private RorCamera() {}

    static void tick(Minecraft mc) {
        boolean running = GzHud.state.get(0) == 1;
        if (running && !active) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (!running && active) mc.options.setCameraType(CameraType.FIRST_PERSON);
        active = running;
        CameraType type = mc.options.getCameraType();
        if (running && !type.isFirstPerson() && type.isMirrored()) mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    static void offset(CalculateDetachedCameraDistanceEvent event) {
        if (!active || event.isCameraFlipped()) return;
        event.setDistance(BACK);
        try {
            if (move == null) {
                move = Camera.class.getDeclaredMethod("move", float.class, float.class, float.class);
                move.setAccessible(true);
            }
            // оси: вперёд, вверх, влево
            move.invoke(event.getCamera(), 0f, UP, -RIGHT);
        } catch (ReflectiveOperationException ignored) {
            // без смещения останется обычный вид сзади
        }
    }

    // в виде от третьего лица игра не рисует прицел, рисуем свой там, куда смотрит персонаж
    static void crosshair(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        CameraType type = mc.options.getCameraType();
        if (!active || mc.player == null || type.isFirstPerson() || type.isMirrored()) return;
        Vec3 eye = mc.player.getEyePosition();
        var aimed = AimAssist.target;
        double distance = aimed != null ? aimed.position().add(0, aimed.getBbHeight() * 0.6, 0).distanceTo(eye)
                : mc.player.pick(32, 1, false).getLocation().distanceTo(eye);
        int color = aimed != null ? 0xFFFF4444 : 0xFFFFFFFF;
        double focal = g.guiHeight() / 2.0 / Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        int x = g.guiWidth() / 2 - (int) (RIGHT / (BACK + distance) * focal);
        int y = g.guiHeight() / 2 + (int) (UP / (BACK + distance) * focal);
        g.fill(x - 5, y, x + 6, y + 1, color);
        g.fill(x, y - 5, x + 1, y + 6, color);
    }
}
