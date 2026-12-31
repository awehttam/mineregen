package dev.mineregen;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MineRegen implements ModInitializer {
	static final Logger LOGGER = LoggerFactory.getLogger("mineregen");

	private static Config config;
	private static Map<Block, Long> delays = Map.of();
	private static boolean respawning;

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> apply(Config.load()));

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				dispatcher.register(Commands.literal("mineregen")
						.executes(context -> showConfig(context.getSource()))
						.then(Commands.literal("reload")
								.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
								.executes(context -> reloadConfig(context.getSource())))));

		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (level instanceof ServerLevel serverLevel) {
				onBlockMined(serverLevel, pos, state, player.isCreative());
			}
		});

		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			// Once a second is precise enough for delays measured in minutes.
			if (level.getGameTime() % 20 == 0) {
				respawnDueOres(level);
			}
		});
	}

	private static void apply(Config loaded) {
		config = loaded;
		delays = loaded.delays;
	}

	/** Keeps the current configuration if the file can't be read. Ores already pending keep their due time. */
	private static int reloadConfig(CommandSourceStack source) {
		try {
			apply(Config.read());
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Could not reload the configuration", e);
			source.sendFailure(Component.literal(
					"Could not reload MineRegen configuration, keeping the current one. See the server log."));
			return 0;
		}

		source.sendSuccess(() -> Component.literal("MineRegen configuration reloaded."), true);
		return 1;
	}

	/** Shows the configuration in use, which may differ from the file if it was edited since it was loaded. */
	private static int showConfig(CommandSourceStack source) {
		StringBuilder text = new StringBuilder("MineRegen respawn delays:");

		config.ores.forEach((name, ore) -> {
			String delay = ore.minutes() > 0
					? BigDecimal.valueOf(ore.minutes()).stripTrailingZeros().toPlainString() + " min"
					: "disabled";
			text.append('\n').append(name).append(": ").append(delay)
					.append(" (").append(String.join(", ", ore.blocks()).replace("minecraft:", "")).append(')');
		});

		source.sendSuccess(() -> Component.literal(text.toString()), false);
		return config.ores.size();
	}

	/** Called for every block that changes during play. */
	public static void onBlockPlaced(ServerLevel level, BlockPos pos, BlockState state) {
		// Untimed ores are tracked too, so adding them to the config later does not regrow placed ones.
		if (!respawning && (delays.containsKey(state.getBlock()) || state.is(ConventionalBlockTags.ORES))) {
			OreData data = OreData.get(level);

			if (data.placed.add(pos.asLong())) {
				data.setDirty();
			}
		}
	}

	private static void onBlockMined(ServerLevel level, BlockPos pos, BlockState state, boolean creative) {
		OreData data = OreData.get(level);

		if (data.placed.remove(pos.asLong())) {
			data.setDirty();
			return;
		}

		long delay = delays.getOrDefault(state.getBlock(), 0L);

		if (!creative && delay > 0) {
			long key = pos.asLong();
			// The default state, so that lit redstone ore comes back unlit.
			data.pending.put(key, new OreData.Pending(key, state.getBlock().defaultBlockState(), level.getGameTime() + delay));
			data.setDirty();
		}
	}

	private static void respawnDueOres(ServerLevel level) {
		OreData data = OreData.get(level);
		long now = level.getGameTime();
		var iterator = data.pending.values().iterator();

		while (iterator.hasNext()) {
			OreData.Pending ore = iterator.next();

			if (ore.dueTime() > now) {
				continue;
			}

			BlockPos pos = BlockPos.of(ore.pos());

			// Wait rather than load chunks, overwrite what someone built, or bury a player or mob.
			if (!level.isLoaded(pos)
					|| !level.getBlockState(pos).canBeReplaced()
					|| !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), entity -> !entity.isSpectator()).isEmpty()) {
				continue;
			}

			respawning = true;

			try {
				level.setBlock(pos, ore.state(), Block.UPDATE_ALL);
			} finally {
				respawning = false;
			}

			data.placed.remove(ore.pos());
			iterator.remove();
			data.setDirty();
		}
	}
}
