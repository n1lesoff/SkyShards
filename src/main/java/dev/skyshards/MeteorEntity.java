package dev.skyshards;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Летящая звезда. Большая оставляет кратер с метеоритом, малая (атака Хранителя) только ранит. */
public class MeteorEntity extends Entity {
	private static final EntityDataAccessor<Boolean> SMALL = SynchedEntityData.defineId(MeteorEntity.class, EntityDataSerializers.BOOLEAN);
	private Vec3 start = Vec3.ZERO, end = Vec3.ZERO;
	private int flight = 90;
	private boolean ready;

	public MeteorEntity(EntityType<? extends MeteorEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public void setup(Vec3 from, Vec3 to, boolean small) {
		start = from;
		end = to;
		flight = small ? 32 : 90;
		ready = true;
		entityData.set(SMALL, small);
		snapTo(from);
	}

	public boolean isSmall() {
		return entityData.get(SMALL);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(SMALL, false);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (!ready || tickCount > flight + 5) {
			discard();
			return;
		}
		double t = Math.min(1, tickCount / (double) flight);
		setPos(start.lerp(end, t));
		boolean small = isSmall();
		trail(level, ParticleTypes.END_ROD, small ? 2 : 5, small ? 0.1 : 0.4);
		trail(level, ParticleTypes.SOUL_FIRE_FLAME, small ? 2 : 7, small ? 0.1 : 0.7);
		if (!small) {
			trail(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, 1, 0.3);
			if (tickCount % 8 == 0) level.playSound(null, blockPosition(), SoundEvents.BREEZE_SHOOT, SoundSource.AMBIENT, 6f, 0.5f);
		} else if (tickCount % 4 == 0) {
			// предупреждение на земле: отойди
			for (int i = 0; i < 16; i++) {
				double a = i * Math.PI / 8;
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x + Math.cos(a) * 2.4, end.y + 0.15, end.z + Math.sin(a) * 2.4, 1, 0, 0, 0, 0);
			}
		}
		if (t >= 1) {
			if (small) smallImpact(level);
			else impact(level);
			discard();
		}
	}

	private void trail(ServerLevel level, ParticleOptions particle, int count, double spread) {
		Vec3 step = end.subtract(start).scale(1.0 / flight);
		// между тиками звезда пролетает пару блоков, поэтому след заполняется в три приёма
		for (int i = 0; i < 3; i++) {
			level.sendParticles(particle, true, true, getX() - step.x * i / 3, getY() + 0.6 - step.y * i / 3, getZ() - step.z * i / 3, count, spread, spread, spread, 0.02);
		}
	}

	private void smallImpact(ServerLevel level) {
		level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y + 0.5, end.z, 2, 0.4, 0.2, 0.4, 0);
		level.sendParticles(ParticleTypes.END_ROD, end.x, end.y + 0.3, end.z, 25, 0.3, 0.2, 0.3, 0.2);
		level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 1.5f);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(2.4), e -> !(e instanceof Enemy))) {
			e.hurtServer(level, level.damageSources().magic(), 7f);
		}
	}

	private void impact(ServerLevel level) {
		BlockPos ground = BlockPos.containing(end);
		level.explode(this, end.x, end.y + 1, end.z, 4f, Level.ExplosionInteraction.NONE);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, end.x, end.y + 1, end.z, 3, 1.5, 0.5, 1.5, 0);
		level.sendParticles(ParticleTypes.END_ROD, true, true, end.x, end.y + 1, end.z, 160, 1, 1, 1, 0.6);
		BlockPos core = crater(level, ground);
		SkyData.get(level).add(core);

		int near = 0;
		for (ServerPlayer p : level.players()) {
			double distance = p.position().distanceTo(end);
			if (distance > 200) continue;
			SkyShards.award(p, "witness");
			p.sendOverlayMessage(Component.translatable("msg.skyshards.impact").withStyle(ChatFormatting.AQUA));
			level.playSound(null, p.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 1.2f, 0.6f);
			if (distance < 120) near++;
		}
		guards(level, core, 2 + Math.min(near, 4));
	}

	private BlockPos crater(ServerLevel level, BlockPos ground) {
		var random = level.getRandom();
		if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			level.setBlockAndUpdate(ground, ModContent.METEORITE.defaultBlockState());
			return ground;
		}
		int r = 5;
		for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-r, -4, -r), ground.offset(r, 7, r))) {
			double dx = pos.getX() - ground.getX(), dy = (pos.getY() - ground.getY() - 1) * (pos.getY() > ground.getY() ? 0.6 : 1.25), dz = pos.getZ() - ground.getZ();
			if (Math.sqrt(dx * dx + dy * dy + dz * dz) + random.nextDouble() * 0.7 < 5.0 && breakable(level, pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
		}
		for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-r - 1, -6, -r - 1), ground.offset(r + 1, 2, r + 1))) {
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || !state.isSolid() || !breakable(level, pos) || !level.getBlockState(pos.above()).isAir()) continue;
			double d = Math.sqrt(pos.distSqr(ground.below(3)));
			if (d > 6.5 || random.nextDouble() > 1.15 - d * 0.13) continue;
			int k = random.nextInt(10);
			level.setBlockAndUpdate(pos, (k < 5 ? Blocks.BLACKSTONE : k < 8 ? Blocks.SMOOTH_BASALT : k < 9 ? Blocks.CRYING_OBSIDIAN : Blocks.MAGMA_BLOCK).defaultBlockState());
		}
		BlockPos core = ground;
		while (core.getY() > ground.getY() - 7 && level.getBlockState(core.below()).isAir()) core = core.below();
		level.setBlockAndUpdate(core, ModContent.METEORITE.defaultBlockState());
		int extra = 4 + random.nextInt(4);
		for (int i = 0; i < 40 && extra > 0; i++) {
			BlockPos p = core.relative(Direction.getRandom(random));
			if (random.nextBoolean()) p = p.relative(Direction.getRandom(random));
			BlockState s = level.getBlockState(p);
			if (s.is(ModContent.METEORITE) || !(s.isAir() || breakable(level, p)) || p.getY() > core.getY() + 1) continue;
			if (level.getBlockState(p.below()).isAir()) continue;
			level.setBlockAndUpdate(p, ModContent.METEORITE.defaultBlockState());
			extra--;
		}
		return core;
	}

	private static boolean breakable(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0 && state.getFluidState().isEmpty();
	}

	private void guards(ServerLevel level, BlockPos core, int count) {
		for (int i = 0; i < count; i++) {
			double a = i * Math.PI * 2 / count;
			BlockPos p = BlockPos.containing(core.getX() + Math.cos(a) * 7, core.getY(), core.getZ() + Math.sin(a) * 7);
			p = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
			EntityType<? extends Mob> type = i % 3 == 2 ? EntityTypes.STRAY : EntityTypes.HUSK;
			Mob mob = type.spawn(level, p, EntitySpawnReason.EVENT);
			if (mob != null) mob.setCustomName(Component.translatable("mob.skyshards.scorched"));
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 256 * 256;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
