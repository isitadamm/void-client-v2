package voidclient;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.*;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.*;
import net.minecraft.util.math.*;
import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;

public class AutoAnchor {
    public static boolean onBind = true, detonate = true, doubleAnchor = false, whitelist = false,
        safeAnchor = false, aimAssist = true;
    public static float aimSpeed = 12, minDelay = 50, maxDelay = 100;
    public static boolean pressed;

    // item == null means the detonating click
    private record Step(Item item, BlockPos click, Direction face) {}
    private static final ArrayDeque<Step> steps = new ArrayDeque<>();
    private static long next, deadline;

    static void reset() { steps.clear(); pressed = false; }

    static void tick(MinecraftClient mc) {
        boolean go = pressed;
        pressed = false;
        if (mc.currentScreen != null || mc.player.isSneaking() || mc.world.getRegistryKey() == net.minecraft.world.World.NETHER) {
            steps.clear();
            return;
        }
        if (steps.isEmpty()) {
            if (!(mc.crosshairTarget instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) return;
            boolean isAnchor = mc.world.getBlockState(h.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR);
            if (onBind ? go : isAnchor) plan(mc, h, isAnchor);
            return;
        }
        long now = System.currentTimeMillis();
        if (now > deadline) { steps.clear(); return; }
        Step s = steps.peek();
        Vec3d point = Vec3d.ofCenter(s.click).add(Vec3d.of(s.face.getVector()).multiply(0.5));
        if (point.distanceTo(mc.player.getEyePos()) > 4.5) { steps.clear(); return; }
        if (aimAssist) aim(mc, point);
        // only click what the crosshair is really on
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || !hit.getBlockPos().equals(s.click)
                || (s.item != null && hit.getSide() != s.face) || now < next) return;
        var inv = mc.player.getInventory();
        int slot = -1;
        for (int i = 0; i < 9 && slot < 0; i++) {
            ItemStack stack = inv.getStack(i);
            if (s.item != null ? stack.isOf(s.item)
                    : whitelist ? stack.isIn(ItemTags.SWORDS) || stack.isOf(Items.TOTEM_OF_UNDYING)
                    : !stack.isOf(Items.GLOWSTONE)) slot = i;
        }
        if (slot < 0) { steps.clear(); return; }
        int old = inv.getSelectedSlot();
        inv.setSelectedSlot(slot);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        mc.player.swingHand(Hand.MAIN_HAND);
        inv.setSelectedSlot(old);
        steps.poll();
        next = now + (long) ThreadLocalRandom.current().nextDouble(minDelay, maxDelay + 1);
    }

    private static void plan(MinecraftClient mc, BlockHitResult h, boolean isAnchor) {
        BlockPos anchor = isAnchor ? h.getBlockPos() : h.getBlockPos().offset(h.getSide());
        if (!isAnchor) steps.add(new Step(Items.RESPAWN_ANCHOR, h.getBlockPos(), h.getSide()));
        steps.add(new Step(Items.GLOWSTONE, anchor, Direction.UP));
        // a glowstone block between you and the anchor soaks up the blast
        if (safeAnchor) {
            Direction toward = Direction.getFacing(mc.player.getX() - anchor.getX() - 0.5, 0,
                mc.player.getZ() - anchor.getZ() - 0.5);
            BlockPos shield = anchor.offset(toward);
            if (mc.world.getBlockState(shield).isReplaceable() && !shield.equals(mc.player.getBlockPos()))
                steps.add(new Step(Items.GLOWSTONE, shield.down(), Direction.UP));
        }
        if (detonate) {
            steps.add(new Step(null, anchor, Direction.UP));
            if (doubleAnchor) {
                BlockPos floor = anchor.down();
                steps.add(new Step(Items.RESPAWN_ANCHOR, floor, Direction.UP));
                steps.add(new Step(Items.GLOWSTONE, anchor, Direction.UP));
                steps.add(new Step(null, anchor, Direction.UP));
            }
        }
        deadline = System.currentTimeMillis() + 4000;
    }

    private static void aim(MinecraftClient mc, Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalLength()));
        float step = aimSpeed * 3;
        mc.player.setYaw(mc.player.getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(yaw - mc.player.getYaw()), -step, step));
        mc.player.setPitch(mc.player.getPitch() + MathHelper.clamp(pitch - mc.player.getPitch(), -step, step));
    }
}
