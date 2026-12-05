package io.github.chronicle.lastcouncil.server;

import io.github.chronicle.core.server.SessionGameplay;
import io.github.chronicle.lastcouncil.mixin.DecorationAttachmentAccess;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChiseledBookshelfBlock;
import net.minecraft.block.FlowerPotBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

/** Preserves map furnishings during Council play. */
public final class CouncilFixtures {
    private CouncilFixtures() { }

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!(world instanceof ServerWorld serverWorld) || !protectedDuringPlay(serverWorld)
                    || !protectsContents(world.getBlockState(hit.getBlockPos())))
                return ActionResult.PASS;
            if (player instanceof ServerPlayerEntity actor) {
                SessionGameplay.correctBlock(actor, hit.getBlockPos());
                SessionGameplay.correctInventory(actor);
            }
            return ActionResult.FAIL;
        });
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) ->
                !(world instanceof ServerWorld serverWorld && protectedDuringPlay(serverWorld)
                        && protectsBlock(serverWorld, pos, state)));
    }

    public static boolean protectedDuringPlay(ServerWorld world) {
        return CouncilRuntime.active() && !SessionGameplay.frozen(world.getServer());
    }

    public static boolean preventsTrapdoorOpening(World world, BlockPos pos, BlockState state) {
        return world instanceof ServerWorld serverWorld && !state.get(TrapdoorBlock.OPEN)
                && protectedDuringPlay(serverWorld) && supportsLantern(world, pos);
    }

    private static boolean protectsContents(BlockState state) {
        return state.getBlock() instanceof ChiseledBookshelfBlock
                || state.getBlock() instanceof FlowerPotBlock pot && pot.getContent() != Blocks.AIR;
    }

    private static boolean protectsBlock(ServerWorld world, BlockPos pos, BlockState state) {
        var block = state.getBlock();
        return state.isOf(Blocks.BOOKSHELF) || protectsContents(state) || block instanceof LanternBlock
                || supportsLantern(world, pos)
                || !world.getEntitiesByClass(PaintingEntity.class, new Box(pos).expand(1),
                        painting -> BlockPos.stream(((DecorationAttachmentAccess) painting).chronicle$attachmentBox())
                                .anyMatch(pos::equals)).isEmpty();
    }

    private static boolean supportsLantern(World world, BlockPos pos) {
        return attachedLantern(world.getBlockState(pos.up()), false)
                || attachedLantern(world.getBlockState(pos.down()), true);
    }

    private static boolean attachedLantern(BlockState state, boolean hanging) {
        return state.getBlock() instanceof LanternBlock && state.get(LanternBlock.HANGING) == hanging;
    }
}
