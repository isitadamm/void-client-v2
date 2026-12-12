package voidclient.mixin;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import voidclient.Modules;

@Mixin(ClientPlayerInteractionManager.class)
public class FriendProtectionMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"), cancellable = true)
    private void voidProtectFriend(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (Modules.isProtectedFriend(target)) ci.cancel();
    }
}

