package dev.skyshards;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Помнит, где лежат упавшие звёзды и какой ночью упала последняя. */
public class SkyData extends SavedData {
	private static final int MAX_REMEMBERED = 32;
	private static final Codec<SkyData> CODEC = RecordCodecBuilder.create(i -> i.group(
		BlockPos.CODEC.listOf().fieldOf("meteors").forGetter(d -> d.meteors),
		Codec.LONG.fieldOf("last_night").forGetter(d -> d.lastNight)).apply(i, SkyData::new));
	private static final SavedDataType<SkyData> TYPE = new SavedDataType<>(SkyShards.id("sky"), SkyData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	public final List<BlockPos> meteors;
	private long lastNight;

	public SkyData() {
		this(List.of(), -1);
	}

	private SkyData(List<BlockPos> meteors, long lastNight) {
		this.meteors = new ArrayList<>(meteors);
		this.lastNight = lastNight;
	}

	public static SkyData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public long lastNight() {
		return lastNight;
	}

	public void setLastNight(long night) {
		lastNight = night;
		setDirty();
	}

	public void add(BlockPos pos) {
		meteors.add(pos);
		if (meteors.size() > MAX_REMEMBERED) meteors.removeFirst();
		setDirty();
	}

	public void remove(BlockPos pos) {
		if (meteors.remove(pos)) setDirty();
	}
}
