package dev.mineregen.mixin;

import dev.mineregen.MineRegen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * World generation fills chunks without going through this method, so any ore that
 * arrives here was put there during play (player, piston, command, ...).
 */
@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
	@Shadow
	public abstract Level getLevel();

	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void mineregen$trackPlacedOres(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
		BlockState previous = cir.getReturnValue();
		// Null means nothing changed. Same block means only a property changed (e.g. redstone ore lighting up).
		if (previous != null && previous.getBlock() != state.getBlock() && getLevel() instanceof ServerLevel level) {
			MineRegen.onBlockPlaced(level, pos, state);
		}
	}
}
