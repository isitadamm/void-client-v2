package voidclient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class Fly {
    // blocks per second
    public static int speed = 15, boatSpeed = 20;

    private static Vec3d horizontal(MinecraftClient mc, int bps) {
        var o = mc.options;
        int f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
        int s = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
        if (f == 0 && s == 0) return Vec3d.ZERO;
        double yaw = Math.toRadians(mc.player.getYaw());
        return new Vec3d(-Math.sin(yaw) * f + Math.cos(yaw) * s, 0, Math.cos(yaw) * f + Math.sin(yaw) * s)
            .normalize().multiply(bps / 20.0);
    }

    static void tick(MinecraftClient mc) {
        if (mc.player.hasVehicle()) return;
        int blocksPerSecond = Math.max(1, Math.min(500, speed));
        double y = (mc.options.jumpKey.isPressed() ? 1 : 0) - (mc.options.sneakKey.isPressed() ? 1 : 0);
        Vec3d h = horizontal(mc, blocksPerSecond);
        mc.player.setVelocity(h.x, y * blocksPerSecond / 20.0, h.z);
        mc.player.fallDistance = 0;
    }

    static void boat(MinecraftClient mc) {
        if (!(mc.player.getVehicle() instanceof AbstractBoatEntity boat)) return;
        // Left Alt descends: sneak would dismount and sprint may be held by the Sprint module
        boolean down = mc.currentScreen == null
            && InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_LEFT_ALT);
        double y = mc.options.jumpKey.isPressed() ? boatSpeed / 20.0 : down ? -boatSpeed / 20.0 : 0.04;
        Vec3d h = horizontal(mc, boatSpeed);
        boat.setYaw(mc.player.getYaw());
        boat.setVelocity(h.x, y, h.z);
    }
}

