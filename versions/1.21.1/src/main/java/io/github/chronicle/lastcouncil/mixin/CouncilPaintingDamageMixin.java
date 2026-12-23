package io.github.chronicle.lastcouncil.mixin;

import io.github.chronicle.lastcouncil.server.CouncilFixtures;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.BlockAttachedEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockAttachedEntity.class)
abstract class CouncilPaintingDamageMixin {
    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void chronicle$preservePainting(DamageSource source, float amount,
                                            CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof PaintingEntity painting && painting.getWorld() instanceof ServerWorld world && CouncilFixtures.protectedDuringPlay(world))
            callback.setReturnValue(false);
    }
}
