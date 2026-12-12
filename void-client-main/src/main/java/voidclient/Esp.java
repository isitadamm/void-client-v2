package voidclient;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.entity.*;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.world.chunk.*;
import java.util.*;

public class Esp {
    public static boolean players = true, mobs = true, entityTracers = true, blockTracers = false;
    public static int entityRange = 512, blockRange = 128;
    public static final Set<Block> targets = new LinkedHashSet<>();
    public static boolean healthPlayers = true, healthMobs = true;
    public static float healthSize = 1;
    public static int coordsRange = 128;
    static Module entityModule, blockModule, healthModule;
    private static final Map<Long, List<BlockPos>> found = new HashMap<>();
    private static final ArrayDeque<ChunkPos> queue = new ArrayDeque<>();
    private static Object lastWorld;

    public static boolean shows(Entity e) {
        var me = MinecraftClient.getInstance().player;
        if (entityModule == null || !entityModule.enabled || me == null || e == me
                || !(e instanceof LivingEntity) || e instanceof ArmorStandEntity
                || me.distanceTo(e) > entityRange) return false;
        return e instanceof PlayerEntity ? players : mobs;
    }
    public static boolean hasHealthTag(Entity e) {
        var me = MinecraftClient.getInstance().player;
        if (healthModule == null || !healthModule.enabled || me == null || e == me
                || !(e instanceof LivingEntity l) || !l.isAlive() || e instanceof ArmorStandEntity) return false;
        return e instanceof PlayerEntity ? healthPlayers : healthMobs;
    }
    static void reset() { found.clear(); queue.clear(); }
    static void scan(MinecraftClient mc) {
        if (lastWorld != mc.world) { reset(); lastWorld = mc.world; }
        if (targets.isEmpty()) return;
        ChunkPos center = mc.player.getChunkPos();
        if (queue.isEmpty()) {
            int r = Math.min((blockRange + 15) / 16, mc.options.getViewDistance().getValue() + 1);
            found.keySet().removeIf(k -> center.getChebyshevDistance(new ChunkPos(k)) > r);
            List<ChunkPos> next = new ArrayList<>();
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) next.add(new ChunkPos(center.x + x, center.z + z));
            next.sort(Comparator.comparingInt(center::getChebyshevDistance)); queue.addAll(next);
        }
        for (int n = 0; n < 8 && !queue.isEmpty(); n++) {
            ChunkPos pos = queue.poll();
            WorldChunk chunk = (WorldChunk) mc.world.getChunkManager().getChunk(pos.x, pos.z, ChunkStatus.FULL, false);
            if (chunk == null) { found.remove(pos.toLong()); continue; }
            List<BlockPos> hits = new ArrayList<>(); ChunkSection[] sections = chunk.getSectionArray();
            for (int i = 0; i < sections.length && hits.size() < 256; i++) {
                ChunkSection sec = sections[i]; if (!sec.hasAny(st -> targets.contains(st.getBlock()))) continue;
                for (int j = 0; j < 4096 && hits.size() < 256; j++) {
                    int x=j&15,z=j>>4&15,y=j>>8;
                    if(targets.contains(sec.getBlockState(x,y,z).getBlock())) hits.add(new BlockPos(pos.getStartX()+x,chunk.getBottomY()+i*16+y,pos.getStartZ()+z));
                }
            }
            found.put(pos.toLong(), hits);
        }
    }
    static void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        // Uses vanilla's supported outline rendering for entities on 1.21.11.
        for (Entity e : mc.world.getEntities()) e.setGlowing(shows(e));
        if (blockModule == null || !blockModule.enabled || targets.isEmpty()) return;
        var camera = mc.gameRenderer.getCamera().getCameraPos();
        var matrices = ctx.matrices();
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        var vertices = ctx.consumers().getBuffer(RenderLayers.lines());
        for (List<BlockPos> chunk : found.values()) for (BlockPos pos : chunk) {
            if (mc.player.squaredDistanceTo(Vec3d.ofCenter(pos)) > blockRange * blockRange) continue;
            var shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
            VertexRendering.drawOutline(matrices, vertices, shape, pos.getX(), pos.getY(), pos.getZ(), 0xFF55D6FF, 2.0f);
        }
        matrices.pop();
    }

    static void renderHud(net.minecraft.client.gui.DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        int y=30;
        if (healthModule != null && healthModule.enabled) for (PlayerEntity p : mc.world.getPlayers()) {
            if (p==mc.player || !hasHealthTag(p) || mc.player.distanceTo(p)>entityRange) continue;
            c.drawText(mc.textRenderer, p.getName().getString()+"  "+Math.ceil(p.getHealth()+p.getAbsorptionAmount())+" HP", 6,y,0xFFFFFFFF,true);y+=11;
        }
        Module coords=Modules.ALL.stream().filter(m->m.name.equals("PlayerCoords")).findFirst().orElse(null);
        if (coords!=null && coords.enabled) for (PlayerEntity p:mc.world.getPlayers()) {
            if(p==mc.player||mc.player.distanceTo(p)>coordsRange)continue;
            c.drawText(mc.textRenderer,p.getName().getString()+"  "+p.getBlockPos().toShortString(),6,y,0xFF65D6F2,true);y+=11;
        }
    }
}

