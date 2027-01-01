package com.example.gz;

import java.lang.reflect.Method;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;

// камера над персонажем на время забега; F5 переключает на вид от первого лица и обратно
final class RorCamera {
    private static final float UP = 1.65f, BACK = 5.8f;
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
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        Vec3 eye = p.getEyePosition();
        Vec3 up = Vec3.directionFromRotation(p.getXRot() - 90, p.getYRot());
        Vec3 back = p.getLookAngle().scale(-BACK);
        float scale = 1f;
        // Check the whole sight line and the vertical lift before vanilla's own zoom check.
        for (Vec3 delta : new Vec3[]{up.scale(UP), up.scale(UP).add(back)}) {
            for (double x : new double[]{-0.16, 0.16}) for (double z : new double[]{-0.16, 0.16}) {
                Vec3 from = eye.add(x, 0, z);
                var hit = p.level().clip(new ClipContext(from, from.add(delta),
                        ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
                if (hit.getType() == HitResult.Type.BLOCK)
                    scale = Math.min(scale, (float) Math.max(0, (hit.getLocation().distanceTo(from) - 0.25) / delta.length()));
            }
        }
        event.setDistance(BACK * scale);
        try {
            if (move == null) {
                move = Camera.class.getDeclaredMethod("move", float.class, float.class, float.class);
                move.setAccessible(true);
            }
            // оси: вперёд, вверх, влево
            move.invoke(event.getCamera(), 0f, UP * scale, 0f);
        } catch (ReflectiveOperationException ignored) {
            // без смещения останется обычный вид сзади
        }
    }

}
