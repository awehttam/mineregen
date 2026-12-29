package dev.mineregen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Per-dimension state, saved with the world. */
final class OreData extends SavedData {
	/** Positions holding ores that were placed during play. */
	final LongSet placed = new LongOpenHashSet();
	/** Mined natural ores waiting to come back, by position. */
	final Long2ObjectMap<Pending> pending = new Long2ObjectOpenHashMap<>();

	record Pending(long pos, BlockState state, long dueTime) {
		static final Codec<Pending> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.LONG.fieldOf("pos").forGetter(Pending::pos),
				BlockState.CODEC.fieldOf("state").forGetter(Pending::state),
				Codec.LONG.fieldOf("due_time").forGetter(Pending::dueTime)
		).apply(instance, Pending::new));
	}

	private static final Codec<OreData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.listOf().fieldOf("placed").forGetter(data -> List.copyOf(data.placed)),
			Pending.CODEC.listOf().fieldOf("pending").forGetter(data -> List.copyOf(data.pending.values()))
	).apply(instance, OreData::new));

	// Fabric API permits a null DataFixTypes for modded saved data.
	private static final SavedDataType<OreData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath("mineregen", "ores"), OreData::new, CODEC, null);

	private OreData() {
	}

	private OreData(List<Long> placed, List<Pending> pending) {
		placed.forEach(pos -> this.placed.add(pos.longValue()));
		pending.forEach(entry -> this.pending.put(entry.pos(), entry));
	}

	static OreData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}
}
