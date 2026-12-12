package voidclient.mixin;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import voidclient.Esp;

// hides the vanilla name tag so it does not overlap ours
@Mixin(LivingEntityRenderer.class)
public class LabelMixin {
    @Inject(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
    private void voidHideLabel(LivingEntity e, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (Esp.hasHealthTag(e) || Esp.shows(e)) cir.setReturnValue(false);
    }
}
