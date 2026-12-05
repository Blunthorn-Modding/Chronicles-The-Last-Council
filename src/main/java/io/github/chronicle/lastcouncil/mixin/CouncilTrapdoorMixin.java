package io.github.chronicle.lastcouncil.mixin;

import io.github.chronicle.core.server.SessionGameplay;
import io.github.chronicle.lastcouncil.server.CouncilFixtures;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.block.WireOrientation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TrapdoorBlock.class)
abstract class CouncilTrapdoorMixin {
    @Inject(method = "flip", at = @At("HEAD"), cancellable = true)
    private void chronicle$keepLanternOnTrapdoor(BlockState state, World world, BlockPos pos, PlayerEntity player,
                                                CallbackInfo callback) {
        if (!CouncilFixtures.preventsTrapdoorOpening(world, pos, state)) return;
        if (player instanceof ServerPlayerEntity actor) SessionGameplay.correctBlock(actor, pos);
        callback.cancel();
    }

    @Inject(method = "neighborUpdate", at = @At("HEAD"), cancellable = true)
    private void chronicle$keepLanternOnPoweredTrapdoor(BlockState state, World world, BlockPos pos,
                                                       Block source, WireOrientation orientation, boolean notify,
                                                       CallbackInfo callback) {
        if (CouncilFixtures.preventsTrapdoorOpening(world, pos, state) && world.isReceivingRedstonePower(pos))
            callback.cancel();
    }
}
