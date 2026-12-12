package voidclient.mixin;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import voidclient.Modules;

@Mixin(AbstractBlock.AbstractBlockState.class)
public class XrayMixin {
    @Inject(method="getRenderType",at=@At("HEAD"),cancellable=true)
    private void voidXray(CallbackInfoReturnable<BlockRenderType> cir) {
        if (!Modules.ALL.stream().anyMatch(m -> m.name.equals("Xray") && m.enabled)) return;
        var state=(AbstractBlock.AbstractBlockState)(Object)this;
        var block=state.getBlock();
        String id=Registries.BLOCK.getId(block).getPath();
        boolean ore=id.endsWith("_ore") || id.equals("ancient_debris") || id.startsWith("raw_") && id.endsWith("_block");
        if (!ore && block!=Blocks.BEDROCK && block!=Blocks.CHEST && block!=Blocks.TRAPPED_CHEST
                && block!=Blocks.ENDER_CHEST && block!=Blocks.SPAWNER) cir.setReturnValue(BlockRenderType.INVISIBLE);
    }
}

