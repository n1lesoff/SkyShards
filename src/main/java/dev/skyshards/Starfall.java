package dev.skyshards;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Каждую ночь роняет звезду недалеко от одного из игроков. */
public final class Starfall {
	private static final long DAY = 24000, NIGHT_START = 13500, NIGHT_END = 22500, LATEST = 18000;
	private static final int MIN_DISTANCE = 40, MAX_DISTANCE = 85;
	private static final List<Pending> PENDING = new ArrayList<>();

	private record Pending(ServerLevel level, java.util.UUID player, long time) {
	}

	private Starfall() {
	}

	public static boolean isNight(ServerLevel level) {
		long time = Math.floorMod(level.getDefaultClockTime(), DAY);
		return time >= 13000 && time <= 23000;
	}

	public static void tick(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD) return;
		long now = level.getServer().getTickCount();
		for (Iterator<Pending> it = PENDING.iterator(); it.hasNext();) {
			Pending p = it.next();
			if (p.level.getServer() != level.getServer()) {
				it.remove();
			} else if (now >= p.time) {
				it.remove();
				ServerPlayer player = level.getServer().getPlayerList().getPlayer(p.player);
				if (player != null && player.level() == level) launch(level, player);
			}
		}
		if (now % 20 != 0) return;
		long clock = level.getDefaultClockTime(), time = Math.floorMod(clock, DAY), night = Math.floorDiv(clock, DAY);
		if (time < NIGHT_START || time > NIGHT_END) return;
		SkyData data = SkyData.get(level);
		if (data.lastNight() == night || (time < LATEST && level.getRandom().nextInt(150) != 0)) return;
		ServerPlayer player = level.getRandomPlayer();
		if (player != null && !player.isSpectator() && launch(level, player)) data.setLastNight(night);
	}

	public static void shower(ServerLevel level, ServerPlayer player, int count) {
		long now = level.getServer().getTickCount();
		for (int i = 0; i < count; i++) PENDING.add(new Pending(level, player.getUUID(), now + 20 + i * 45L));
	}

	public static boolean launch(ServerLevel level, ServerPlayer player) {
		BlockPos target = findPlace(level, player);
		if (target == null) return false;
		launchAt(level, target, player.position(), false);
		for (ServerPlayer p : level.players()) {
			Vec3 to = Vec3.atCenterOf(target).subtract(p.position());
			if (to.horizontalDistance() > 250) continue;
			p.sendSystemMessage(Component.translatable("msg.skyshards.fall", direction(to), Math.round(to.horizontalDistance() / 10) * 10).withStyle(ChatFormatting.AQUA));
			level.playSound(null, p.blockPosition(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.AMBIENT, 2f, 0.5f);
		}
		return true;
	}

	public static MeteorEntity launchAt(ServerLevel level, BlockPos target, Vec3 from, boolean small) {
		MeteorEntity meteor = ModContent.METEOR.create(level, EntitySpawnReason.EVENT);
		if (meteor == null) return null;
		Vec3 end = Vec3.atBottomCenterOf(target);
		// летит над головой игрока в сторону места падения
		Vec3 back = from.subtract(end).horizontal();
		back = back.lengthSqr() < 1 ? new Vec3(1, 0, 0) : back.normalize();
		meteor.setup(end.add(back.scale(small ? 6 : 38)).add(0, small ? 28 : 85, 0), end, small);
		level.addFreshEntity(meteor);
		return meteor;
	}

	private static BlockPos findPlace(ServerLevel level, ServerPlayer player) {
		var random = level.getRandom();
		for (int i = 0; i < 40; i++) {
			double angle = random.nextDouble() * Math.PI * 2, distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
			if (i > 25) distance *= 0.6;
			BlockPos column = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY(), player.getZ() + Math.sin(angle) * distance);
			if (!level.isPositionEntityTicking(column)) continue;
			BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
			if (ground.getY() <= level.getMinY() + 8 || !level.getFluidState(ground.below()).isEmpty()) continue;
			if (level.hasNearbyAlivePlayer(ground.getX(), ground.getY(), ground.getZ(), 18) || nearBuilding(level, ground)) continue;
			return ground;
		}
		return null;
	}

	/** Сундуки, печи, кровати, таблички: рядом с ними звёзды не падают. */
	private static boolean nearBuilding(ServerLevel level, BlockPos center) {
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-9, -5, -9), center.offset(9, 8, 9))) {
			if (level.getBlockState(pos).hasBlockEntity()) return true;
		}
		return false;
	}

	public static Component direction(Vec3 to) {
		double yaw = Math.toDegrees(Math.atan2(-to.x, to.z));
		return Component.translatable("dir.skyshards." + Math.floorMod(Math.round(yaw / 45), 8));
	}
}
