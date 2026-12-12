package voidclient;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import java.util.concurrent.ThreadLocalRandom;
import org.lwjgl.glfw.GLFW;

public class CrystalAura {
    public static boolean auto = true, players = true, mobs = false, byHealth = false,
        autoObsidian = true, antiSuicide = true, fastPlace = false;
    // 0 = automatic, 1 = hold use, 2 = toggle with the configured key.
    public static int activationMode = 0, activationKeyCode = -1, fastDelayMs = 0;
    public static float range = 4.5f, maxAngle = 120, aimSpeed = 4.5f, minEfficiency = 50,
        minDelay = 50, maxDelay = 150, maxSelf = 8;
    private static long next;
    private static boolean activationKeyWasDown, keyActivated;

    static void tick(MinecraftClient mc) {
        if (mc.currentScreen != null || mc.player.isSpectator()) return;
        if (!active(mc)) return;
        LivingEntity target = target(mc);
        if (target == null) return;

        // 1: break the best existing crystal
        EndCrystalEntity crystal = null;
        float best = 0;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof EndCrystalEntity c) || !reachable(mc, c.getEntityPos())) continue;
            float score = score(mc, target, c.getEntityPos());
            if (score > best) { best = score; crystal = c; }
        }
        if (crystal != null) {
            if (aim(mc, crystal.getBoundingBox().getCenter()) && ready(false)) {
                mc.interactionManager.attackEntity(mc.player, crystal);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }

        // 2: place a crystal on obsidian or bedrock
        BlockPos base = null, spot = null;
        float baseScore = 0, spotScore = 0;
        BlockPos center = target.getBlockPos();
        for (BlockPos p : BlockPos.iterate(center.add(-3, -2, -3), center.add(3, 1, 3))) {
            if (!reachable(mc, Vec3d.ofCenter(p))) continue;
            if (!mc.world.isAir(p.up()) || !mc.world.getOtherEntities(null,
                    new Box(p.up()).stretch(0, 1, 0)).isEmpty()) continue;
            float score = score(mc, target, Vec3d.ofBottomCenter(p.up()));
            if (score <= 0) continue;
            var state = mc.world.getBlockState(p);
            if (state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK)) {
                if (score > baseScore) { baseScore = score; base = p.toImmutable(); }
            } else if (state.isReplaceable() && !mc.world.getBlockState(p.down()).isReplaceable()
                    && mc.world.getOtherEntities(null, new Box(p)).isEmpty() && score > spotScore) {
                spotScore = score;
                spot = p.toImmutable();
            }
        }
        if (base != null) {
            if (aim(mc, Vec3d.ofCenter(base).add(0, 0.5, 0))) use(mc, Items.END_CRYSTAL, base);
        } else if (autoObsidian && spot != null) {
            if (aim(mc, Vec3d.ofCenter(spot).add(0, -0.5, 0))) use(mc, Items.OBSIDIAN, spot.down());
        }
    }

    private static LivingEntity target(MinecraftClient mc) {
        LivingEntity best = null;
        double bestValue = Double.MAX_VALUE;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity l) || e == mc.player || !l.isAlive()) continue;
            if (Modules.isProtectedFriend(e)) continue;
            if (e instanceof PlayerEntity p ? !players || p.isCreative() || p.isSpectator()
                    : !(mobs && e instanceof MobEntity)) continue;
            double d = mc.player.distanceTo(e);
            if (d > range + 3) continue;
            double value = byHealth ? l.getHealth() : d;
            if (value < bestValue) { bestValue = value; best = l; }
        }
        return best;
    }

    private static boolean active(MinecraftClient mc) {
        if (activationMode == 0) return true;
        if (activationMode == 1) return mc.options.useKey.isPressed();
        boolean down = activationKeyCode >= 0
            && GLFW.glfwGetKey(mc.getWindow().getHandle(), activationKeyCode) == GLFW.GLFW_PRESS;
        if (down && !activationKeyWasDown) keyActivated = !keyActivated;
        activationKeyWasDown = down;
        return keyActivated;
    }

    // estimated damage to the target, or 0 if this explosion should not happen
    private static float score(MinecraftClient mc, LivingEntity target, Vec3d pos) {
        if (antiSuicide && MathHelper.floor(pos.y) == MathHelper.floor(mc.player.getY())) return 0;
        float self = damage(mc.player, pos), other = damage(target, pos);
        if (self > maxSelf || self >= mc.player.getHealth() + mc.player.getAbsorptionAmount()) return 0;
        if (other <= 0 || other * 100 / (other + self) < minEfficiency) return 0;
        return other;
    }

    // ignores cover and enchantments, so it errs on the high side
    private static float damage(LivingEntity e, Vec3d pos) {
        double impact = 1 - Math.sqrt(e.squaredDistanceTo(pos)) / 12;
        if (impact <= 0) return 0;
        float raw = (float) ((impact * impact + impact) / 2 * 7 * 12 + 1);
        float armor = e.getArmor();
        float tough = (float) e.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        float defence = MathHelper.clamp(armor - raw / (2 + tough / 4), armor * 0.2f, 20);
        return raw * (1 - defence / 25);
    }

    private static boolean reachable(MinecraftClient mc, Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        return d.length() <= range
            && Math.toDegrees(Math.acos(MathHelper.clamp(d.normalize().dotProduct(mc.player.getRotationVec(1)), -1, 1)))
                <= maxAngle / 2;
    }

    private static boolean aim(MinecraftClient mc, Vec3d point) {
        Vec3d d = point.subtract(mc.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalLength()));
        float dy = MathHelper.wrapDegrees(yaw - mc.player.getYaw()), dp = pitch - mc.player.getPitch();
        float step = aimSpeed * 10;
        mc.player.setYaw(mc.player.getYaw() + MathHelper.clamp(dy, -step, step));
        mc.player.setPitch(mc.player.getPitch() + MathHelper.clamp(dp, -step, step));
        return Math.abs(dy) <= step && Math.abs(dp) <= step;
    }

    private static boolean ready(boolean crystalPlacement) {
        long now = System.currentTimeMillis();
        if (now < next) return false;
        next = now + (crystalPlacement && fastPlace ? Math.max(0, fastDelayMs)
            : (long) ThreadLocalRandom.current().nextDouble(minDelay, maxDelay + 1));
        return true;
    }

    private static void use(MinecraftClient mc, Item item, BlockPos on) {
        var inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (!inv.getStack(i).isOf(item)) continue;
            if (!ready(item == Items.END_CRYSTAL)) return;
            int old = inv.getSelectedSlot();
            inv.setSelectedSlot(i);
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(on).add(0, 0.5, 0), Direction.UP, on, false));
            mc.player.swingHand(Hand.MAIN_HAND);
            inv.setSelectedSlot(old);
            return;
        }
    }
}

