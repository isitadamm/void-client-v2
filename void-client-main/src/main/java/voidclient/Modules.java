package voidclient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.item.BlockItem;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.*;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.*;
import org.lwjgl.glfw.GLFW;

public class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    private static int ticks;
    private static final Set<UUID> online = new HashSet<>();
    private static final Set<String> friends = new HashSet<>();
    private static final Map<Module, Boolean> bindStates = new IdentityHashMap<>();
    private static boolean initializedPlayerList;
    public static Module friendProtection;
    public static int autoClickerCps = 10, autoTotemDelayMs = 250;
    public static boolean autoTotemOpenInventory = true;
    public static double aimAssistRange = 4.5;
    public static float aimAssistStrength = 0.20f, aimAssistFov = 60;
    private static long nextAutoClick, nextTotemAction;
    private static int totemPhase, totemSlot = -1;
    private static boolean airPlaceWasDown;

    private static Module add(String c, String n, String i, java.util.function.Consumer<MinecraftClient> t) {
        Module m = new Module(c, n, i, t); ALL.add(m); return m;
    }

    static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        ticks++;
        updatePlayerPresence(mc);
        for (Module m : ALL) if (m.keyCode >= 0) {
            boolean pressed = GLFW.glfwGetKey(mc.getWindow().getHandle(), m.keyCode) == GLFW.GLFW_PRESS;
            boolean wasPressed = bindStates.getOrDefault(m, false);
            if (pressed && !wasPressed) m.toggle();
            bindStates.put(m, pressed);
        }
        for (Module m : ALL) if (m.enabled) m.tick.accept(mc);
    }

    private static void updatePlayerPresence(MinecraftClient mc) {
        Set<UUID> now = new HashSet<>();
        for (PlayerEntity p : mc.world.getPlayers()) if (p != mc.player) now.add(p.getUuid());
        if (initializedPlayerList) for (PlayerEntity p : mc.world.getPlayers()) {
            if (p != mc.player && !online.contains(p.getUuid()) && isEnabled("IntruderAlert"))
                mc.player.sendMessage(Text.literal("[Void] Player joined: " + p.getName().getString()
                    + " at " + p.getBlockPos().toShortString()), false);
        }
        online.clear(); online.addAll(now); initializedPlayerList = true;
    }

    public static boolean isProtectedFriend(Entity entity) {
        return friendProtection != null && friendProtection.enabled && entity instanceof PlayerEntity p
            && friends.contains(p.getUuid().toString());
    }

    public static boolean toggleFriend(PlayerEntity player) {
        String id = player.getUuid().toString();
        if (!friends.remove(id)) { friends.add(id); return true; }
        return false;
    }

    public static boolean isFriend(PlayerEntity player) { return friends.contains(player.getUuid().toString()); }

    public static void suppressCurrentBindPress(Module module) {
        bindStates.put(module, true);
    }

    private static boolean isEnabled(String name) {
        return ALL.stream().anyMatch(m -> m.name.equals(name) && m.enabled);
    }

    private static void attack(MinecraftClient mc, Entity e) {
        if (isProtectedFriend(e)) return;
        mc.interactionManager.attackEntity(mc.player, e);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private static boolean inventoryFree(MinecraftClient mc) {
        return mc.player.currentScreenHandler == mc.player.playerScreenHandler;
    }

    private static void autoTotem(MinecraftClient mc) {
        var player = mc.player;
        var handler = player.playerScreenHandler;
        long now = System.currentTimeMillis();
        if (player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
            if (totemPhase != 0 && mc.currentScreen instanceof InventoryScreen) mc.setScreen(null);
            totemPhase = 0; totemSlot = -1; return;
        }
        if (totemPhase == 0) {
            if (mc.currentScreen != null || now < nextTotemAction) return;
            int nearest = -1, bestDistance = Integer.MAX_VALUE;
            var selected = handler.getSlot(36 + player.getInventory().getSelectedSlot());
            for (int inventoryIndex=0; inventoryIndex<36; inventoryIndex++) {
                if (!player.getInventory().getStack(inventoryIndex).isOf(Items.TOTEM_OF_UNDYING)) continue;
                int slotId=inventoryIndex<9?36+inventoryIndex:inventoryIndex;
                var slot=handler.getSlot(slotId);
                int dx=slot.x-selected.x,dy=slot.y-selected.y,distance=dx*dx+dy*dy;
                if(distance<bestDistance){bestDistance=distance;nearest=slotId;}
            }
            if(nearest<0)return;
            totemSlot=nearest;
            if(autoTotemOpenInventory){
                mc.setScreen(new InventoryScreen(player)); totemPhase=1;
                nextTotemAction=now+Math.max(0,autoTotemDelayMs); return;
            }
            mc.interactionManager.clickSlot(handler.syncId,totemSlot,40,SlotActionType.SWAP,player);
            nextTotemAction=now+Math.max(100,autoTotemDelayMs);return;
        }
        if (!(mc.currentScreen instanceof InventoryScreen)) { totemPhase=0; return; }
        if (totemPhase==1 && now>=nextTotemAction) {
            if(totemSlot<0 || !handler.getSlot(totemSlot).getStack().isOf(Items.TOTEM_OF_UNDYING)){
                mc.setScreen(null);totemPhase=0;return;
            }
            var slot=handler.getSlot(totemSlot);
            double scale=mc.getWindow().getScaleFactor();
            double sx=(mc.getWindow().getScaledWidth()-176)/2.0+slot.x+8.0;
            double sy=(mc.getWindow().getScaledHeight()-166)/2.0+slot.y+8.0;
            GLFW.glfwSetCursorPos(mc.getWindow().getHandle(),sx*scale,(mc.getWindow().getScaledHeight()-sy)*scale);
            mc.interactionManager.clickSlot(handler.syncId,totemSlot,40,SlotActionType.SWAP,player);
            totemPhase=2;nextTotemAction=now+100;return;
        }
        if(totemPhase==2 && (now>=nextTotemAction || player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING))){
            mc.setScreen(null);totemPhase=0;totemSlot=-1;
        }
    }

    private static void airPlace(MinecraftClient mc) {
        boolean down=GLFW.glfwGetMouseButton(mc.getWindow().getHandle(),GLFW.GLFW_MOUSE_BUTTON_RIGHT)==GLFW.GLFW_PRESS;
        boolean pressed=down&&!airPlaceWasDown; airPlaceWasDown=down;
        if(!pressed||mc.currentScreen!=null||mc.player.getMainHandStack().isEmpty()
                ||!(mc.player.getMainHandStack().getItem() instanceof BlockItem)
                ||mc.crosshairTarget!=null&&mc.crosshairTarget.getType()!=HitResult.Type.MISS)return;
        var pos=mc.player.getBlockPos().down();
        if(!mc.world.getBlockState(pos).isReplaceable())return;
        var hit=new BlockHitResult(Vec3d.ofCenter(pos).add(0,0.5,0),Direction.UP,pos,false);
        mc.interactionManager.interactBlock(mc.player,Hand.MAIN_HAND,hit);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    // changes the player on the built-in server, so it does nothing in multiplayer
    private static void invincible(MinecraftClient mc, boolean on) {
        var server = mc.getServer();
        if (!mc.isInSingleplayer() || server == null || mc.player == null) return;
        UUID id = mc.player.getUuid();
        server.execute(() -> {
            var p = server.getPlayerManager().getPlayer(id);
            if (p == null) return;
            boolean value = on || !p.interactionManager.getGameMode().isSurvivalLike();
            if (p.getAbilities().invulnerable == value) return;
            p.getAbilities().invulnerable = value;
            p.sendAbilitiesUpdate();
        });
    }

    public static boolean noKnockback() {
        return ALL.stream().anyMatch(m -> m.enabled && m.name.equals("Velocity"));
    }

    static {
        add("Combat", "Triggerbot", "Hits what you aim at when cooldown is full", mc -> {
            if (mc.currentScreen == null && mc.crosshairTarget instanceof EntityHitResult h
                    && h.getEntity().isAlive() && mc.player.getAttackCooldownProgress(0.5f) >= 1) attack(mc, h.getEntity());
        });
        add("Combat", "AutoClicker", "Hold attack to repeat clicks on a target", mc -> {
            if (mc.currentScreen != null || !mc.options.attackKey.isPressed()) { nextAutoClick = 0; return; }
            if (mc.crosshairTarget instanceof EntityHitResult h && h.getEntity().isAlive()
                    && !isProtectedFriend(h.getEntity()) && System.currentTimeMillis() >= nextAutoClick) {
                attack(mc, h.getEntity());
                nextAutoClick = System.currentTimeMillis() + Math.max(1, 1000 / Math.max(1, autoClickerCps));
            }
        });
        add("Combat", "AimAssist", "Eases your aim toward nearby players", mc -> {
            if (mc.currentScreen != null) return;
            PlayerEntity target = mc.world.getPlayers().stream()
                .filter(p -> p != mc.player && !isProtectedFriend(p) && p.isAlive() && mc.player.distanceTo(p) < aimAssistRange && mc.player.canSee(p))
                .min(Comparator.comparingDouble(p -> mc.player.distanceTo(p))).orElse(null);
            if (target == null) return;
            var d = target.getEyePos().subtract(mc.player.getEyePos());
            float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalLength()));
            float diff = MathHelper.wrapDegrees(yaw - mc.player.getYaw());
            if (Math.abs(diff) < aimAssistFov / 2) {
                mc.player.setYaw(mc.player.getYaw() + diff * aimAssistStrength);
                mc.player.setPitch(mc.player.getPitch() + (pitch - mc.player.getPitch()) * aimAssistStrength);
            }
        });

        add("Combat", "CrystalAura", "Auto place and break crystals", CrystalAura::tick);

        Module anchor = add("Combat", "AutoAnchor", "Press V to use anchors", AutoAnchor::tick);
        anchor.onDisable = AutoAnchor::reset;

        Module sprint = add("Player", "Sprint", "Always sprint", mc -> mc.options.sprintKey.setPressed(true));
        sprint.onDisable = () -> MinecraftClient.getInstance().options.sprintKey.setPressed(false);

        Module bright = add("Render", "Fullbright", "Client-side night vision", mc ->
            mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false)));
        bright.onDisable = () -> {
            var p = MinecraftClient.getInstance().player;
            if (p != null) p.removeStatusEffect(StatusEffects.NIGHT_VISION);
        };

        Esp.entityModule = add("Render", "EntityESP", "Outlines for players and mobs", mc -> {});
        Esp.blockModule = add("Render", "BlockESP", "Highlight selected block types", Esp::scan);
        Esp.blockModule.onDisable = Esp::reset;

        Esp.healthModule = add("Render", "Health Indicator", "Show player health in the HUD", mc -> {});
        add("Render", "PlayerCoords", "Show nearby players and coordinates", mc -> {});

        friendProtection = add("Protection", "FriendProtection", "Block attacks on selected players", mc -> {});

        Module fly = add("Fly", "Fly", "Jump up, sneak down. Right-click: speed", Fly::tick);
        fly.onDisable = () -> {
            var p = MinecraftClient.getInstance().player;
            if (p != null) p.setVelocity(0, 0, 0);
        };
        add("Fly", "BoatFly", "Jump up, L-Alt down. Right-click: speed", Fly::boat);

        Module inv = add("Player", "Invincible", "Singleplayer only: take no damage", mc -> invincible(mc, true));
        inv.onDisable = () -> invincible(MinecraftClient.getInstance(), false);

        add("Player", "Velocity", "Take no knockback", mc -> {});
        Module xray = add("Player", "Xray", "See ores through blocks (normal mode)", mc -> {});
        xray.onEnable = () -> { var mc=MinecraftClient.getInstance(); if(mc.worldRenderer!=null)mc.worldRenderer.reload(); };
        xray.onDisable = () -> { var mc=MinecraftClient.getInstance(); if(mc.worldRenderer!=null)mc.worldRenderer.reload(); };

        Module totem = add("Player", "AutoTotem", "Open inventory, hover a totem, move it to offhand", Modules::autoTotem);
        totem.onDisable = () -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (totemPhase != 0 && mc.currentScreen instanceof InventoryScreen) mc.setScreen(null);
            totemPhase=0; totemSlot=-1;
        };
        add("Player", "AutoTool", "Picks the fastest hotbar tool", mc -> {
            if (!mc.options.attackKey.isPressed() || !(mc.crosshairTarget instanceof BlockHitResult h)
                    || h.getType() != HitResult.Type.BLOCK) return;
            var state = mc.world.getBlockState(h.getBlockPos());
            var inventory = mc.player.getInventory();
            int best = inventory.getSelectedSlot();
            for (int i = 0; i < 9; i++)
                if (inventory.getStack(i).getMiningSpeedMultiplier(state) > inventory.getStack(best).getMiningSpeedMultiplier(state)) best = i;
            inventory.setSelectedSlot(best);
        });
        add("Player", "AirPlace", "Right-click empty air to place a block at your feet", Modules::airPlace);
        add("Player", "ChestSteal", "Empties an open chest", mc -> {
            if (ticks % 2 != 0 || !(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler h)) return;
            for (int i = 0; i < h.getRows() * 9; i++) {
                if (!h.getSlot(i).hasStack()) continue;
                mc.interactionManager.clickSlot(h.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                return;
            }
        });

        add("Protection", "IntruderAlert", "Chat alert when a player joins", mc -> {});

        add("Protection", "AutoLog", "Disconnects at 3 hearts or less", mc -> {
            if (mc.player.getHealth() > 6 || mc.getNetworkHandler() == null) return;
            ALL.stream().filter(m -> m.name.equals("AutoLog")).forEach(Module::toggle);
            mc.getNetworkHandler().getConnection().disconnect(Text.literal("Void AutoLog: low health"));
        });

        add("Protection", "Panic", "Turns every module off", mc ->
            ALL.stream().filter(m -> m.enabled).forEach(Module::toggle));
    }
}

