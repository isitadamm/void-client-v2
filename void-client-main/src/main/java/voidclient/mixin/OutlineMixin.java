package voidclient.mixin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import voidclient.Esp;

@Mixin(MinecraftClient.class)
public class OutlineMixin {
    @Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
    private void voidOutline(Entity e, CallbackInfoReturnable<Boolean> cir) {
        if (Esp.shows(e)) cir.setReturnValue(true);
    }
}
