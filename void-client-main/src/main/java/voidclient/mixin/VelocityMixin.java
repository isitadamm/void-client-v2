package voidclient.mixin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import voidclient.Modules;

@Mixin(ClientPlayNetworkHandler.class)
public class VelocityMixin {
    @Unique private Vec3d voidBefore;

    @Inject(method = "onEntityVelocityUpdate", at = @At("HEAD"), cancellable = true)
    private void voidNoKnockback(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
        var player = MinecraftClient.getInstance().player;
        if (Modules.noKnockback() && player != null && packet.getEntityId() == player.getId()) ci.cancel();
    }

    // explosion knockback: remember velocity, then put it back
    @Inject(method = "onExplosion", at = @At("HEAD"))
    private void voidSave(ExplosionS2CPacket packet, CallbackInfo ci) {
        var player = MinecraftClient.getInstance().player;
        if (player != null) voidBefore = player.getVelocity();
    }

    @Inject(method = "onExplosion", at = @At("TAIL"))
    private void voidRestore(ExplosionS2CPacket packet, CallbackInfo ci) {
        var player = MinecraftClient.getInstance().player;
        if (Modules.noKnockback() && player != null && voidBefore != null) player.setVelocity(voidBefore);
    }
}
