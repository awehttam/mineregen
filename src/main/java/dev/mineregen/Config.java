package dev.mineregen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/** Contents of config/mineregen.json. */
final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	Map<String, Ore> ores = new LinkedHashMap<>();

	/** Respawn delay in ticks for every configured block. A delay of 0 or less disables respawning. */
	transient Map<Block, Long> delays;

	record Ore(double minutes, List<String> blocks) {
	}

	/** Reads the config file, falling back to the defaults if it can't be read. */
	static Config load() {
		try {
			return read();
		} catch (IOException | RuntimeException e) {
			MineRegen.LOGGER.error("Could not load {}, using default respawn times", path(), e);
			Config config = defaults();
			config.delays = config.delays();
			return config;
		}
	}

	/** Reads the config file, first creating it with the defaults if it is missing. */
	static Config read() throws IOException {
		Path path = path();
		Config config = defaults();

		if (Files.exists(path)) {
			config = GSON.fromJson(Files.readString(path), Config.class);
		} else {
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(config));
		}

		config.delays = config.delays();
		return config;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("mineregen.json");
	}

	private Map<Block, Long> delays() {
		Map<Block, Long> delays = new HashMap<>();

		for (Ore ore : ores.values()) {
			for (String name : ore.blocks()) {
				Identifier id = Identifier.tryParse(name);

				if (id == null || BuiltInRegistries.BLOCK.getOptional(id).isEmpty()) {
					MineRegen.LOGGER.warn("Ignoring unknown block '{}' in config", name);
					continue;
				}

				delays.put(BuiltInRegistries.BLOCK.getOptional(id).get(), Math.round(ore.minutes() * 60 * 20));
			}
		}

		return delays;
	}

	private static Config defaults() {
		Config config = new Config();
		config.add("coal", 5, "coal_ore", "deepslate_coal_ore");
		config.add("copper", 7, "copper_ore", "deepslate_copper_ore");
		config.add("iron", 10, "iron_ore", "deepslate_iron_ore");
		config.add("gold", 15, "gold_ore", "deepslate_gold_ore", "nether_gold_ore");
		config.add("redstone", 15, "redstone_ore", "deepslate_redstone_ore");
		config.add("lapis", 15, "lapis_ore", "deepslate_lapis_ore");
		config.add("diamond", 20, "diamond_ore", "deepslate_diamond_ore");
		config.add("emerald", 25, "emerald_ore", "deepslate_emerald_ore");
		config.add("nether_quartz", 7, "nether_quartz_ore");
		config.add("ancient_debris", 30, "ancient_debris");
		return config;
	}

	private void add(String name, double minutes, String... blocks) {
		ores.put(name, new Ore(minutes, List.of(blocks).stream().map(block -> "minecraft:" + block).toList()));
	}
}
