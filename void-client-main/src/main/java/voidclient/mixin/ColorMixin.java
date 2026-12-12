package voidclient.mixin;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import voidclient.Esp;

@Mixin(Entity.class)
public class ColorMixin {
    @Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
    private void voidColor(CallbackInfoReturnable<Integer> cir) {
        if (Esp.shows((Entity) (Object) this)) cir.setReturnValue(0x00FF40);
    }
}
