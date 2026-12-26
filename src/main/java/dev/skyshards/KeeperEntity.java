package dev.skyshards;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Хранитель Кометы. Парит над землёй и чередует удар кулаками, луч и звездопад. */
public class KeeperEntity extends Monster {
	public static final int NONE = 0, SLAM = 1, BEAM = 2, STARS = 3;
	public static final int SLAM_HIT = 22, SLAM_END = 38, BEAM_AIM = 20, BEAM_HIT = 32, BEAM_END = 44, STARS_END = 50;
	private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.INT);
	private static final double BASE_HEALTH = 220, HEALTH_PER_FRIEND = 140;

	private final ServerBossEvent bar = new ServerBossEvent(getUUID(), Component.translatable("entity.skyshards.keeper"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private int cooldown = 60, lonely, lastAttack, lastRanged;
	private Vec3 aim = Vec3.ZERO;
	/** Сколько тиков идёт текущая атака. Считается и на клиенте, для анимации. */
	public int attackTime;

	public KeeperEntity(EntityType<? extends KeeperEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setPersistenceRequired();
		xpReward = 200;
	}

	public static AttributeSupplier.Builder createKeeperAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, BASE_HEALTH).add(Attributes.ATTACK_DAMAGE, 11).add(Attributes.ARMOR, 6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.MOVEMENT_SPEED, 0.3);
	}

	public static KeeperEntity summon(ServerLevel level, Vec3 pos) {
		KeeperEntity keeper = ModContent.KEEPER.create(level, EntitySpawnReason.TRIGGERED);
		if (keeper == null) return null;
		BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(pos));
		keeper.snapTo(pos.x, Math.max(pos.y, ground.getY() + 1), pos.z);
		int players = level.getPlayers(p -> !p.isSpectator() && p.distanceToSqr(pos) < 48 * 48).size();
		keeper.getAttribute(Attributes.MAX_HEALTH).setBaseValue(BASE_HEALTH + HEALTH_PER_FRIEND * Math.max(0, players - 1));
		keeper.setHealth(keeper.getMaxHealth());
		if (!level.addFreshEntity(keeper)) return null;
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 3, pos.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 3, pos.z, 200, 1.5, 2.5, 1.5, 0.3);
		keeper.playSound(SoundEvents.WITHER_SPAWN, 2f, 0.7f);
		level.getPlayers(p -> p.distanceToSqr(pos) < 100 * 100)
			.forEach(p -> p.sendSystemMessage(Component.translatable("msg.skyshards.keeper.wake").withStyle(ChatFormatting.GOLD)));
		return keeper;
	}

	public static boolean isAwake(ServerLevel level, Vec3 pos) {
		return !level.getEntitiesOfClass(KeeperEntity.class, AABB.ofSize(pos, 160, 160, 160)).isEmpty();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ATTACK, NONE);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
		super.onSyncedDataUpdated(data);
		if (ATTACK.equals(data)) attackTime = 0;
	}

	public int attack() {
		return entityData.get(ATTACK);
	}

	public void setAttack(int attack) {
		entityData.set(ATTACK, attack);
		attackTime = 0;
	}

	@Override
	public void tick() {
		super.tick();
		if (attack() != NONE) attackTime++;
		if (!level().isClientSide()) bar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		if (level().isClientSide() && random.nextInt(2) == 0) {
			level().addParticle(ParticleTypes.END_ROD, getRandomX(0.7), getY() + random.nextDouble() * 1.2, getRandomZ(0.7), 0, -0.04, 0);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		boolean angry = getHealth() < getMaxHealth() / 2;
		if (angry && bar.getColor() != BossEvent.BossBarColor.PURPLE) {
			bar.setColor(BossEvent.BossBarColor.PURPLE);
			playSound(SoundEvents.WITHER_SPAWN, 2f, 1.2f);
		}

		Player target = level.getNearestPlayer(getX(), getY(), getZ(), 64, e -> e instanceof Player p && p.isAlive() && !p.isSpectator() && !p.isCreative());
		setTarget(target);
		if (target == null) {
			setDeltaMovement(getDeltaMovement().scale(0.8));
			if (++lonely > 20 * 60) leave(level);
			return;
		}
		lonely = 0;
		move(target);
		if (attack() == NONE) {
			if (--cooldown <= 0) choose(target, angry);
			return;
		}
		switch (attack()) {
			case SLAM -> slam(level);
			case BEAM -> beam(level, target);
			default -> stars(level, angry);
		}
	}

	private void move(LivingEntity target) {
		Vec3 to = target.position().subtract(position());
		double flat = to.horizontalDistance(), wanted = attack() == SLAM && attackTime < SLAM_HIT ? 2.0 : 6.5;
		double push = Math.clamp((flat - wanted) * 0.05, -0.12, 0.30);
		Vec3 dir = flat < 0.1 ? Vec3.ZERO : to.horizontal().normalize();
		double height = target.getY() + 0.6 - getY();
		double up = horizontalCollision ? 0.25 : Math.clamp(height * 0.08, -0.2, 0.25);
		if (attack() == BEAM && attackTime > BEAM_AIM) push = 0;
		Vec3 wish = new Vec3(dir.x * push, up, dir.z * push);
		setDeltaMovement(getDeltaMovement().scale(0.7).add(wish.scale(0.45)));
		getLookControl().setLookAt(target, 30, 30);
		if (flat > 0.1 && !(attack() == BEAM && attackTime > BEAM_AIM)) {
			float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
			setYRot(yaw);
			setYBodyRot(yaw);
		}
	}

	private void choose(LivingEntity target, boolean angry) {
		int next;
		if (distanceTo(target) < 8 && lastAttack != SLAM) {
			next = SLAM;
		} else {
			next = lastRanged == BEAM ? STARS : BEAM;
			lastRanged = next;
		}
		lastAttack = next;
		setAttack(next);
		cooldown = angry ? 18 : 38;
		playSound(next == BEAM ? SoundEvents.WARDEN_SONIC_CHARGE : SoundEvents.BEACON_POWER_SELECT, 2f, next == SLAM ? 0.5f : 0.9f);
	}

	private void slam(ServerLevel level) {
		if (attackTime == SLAM_HIT) {
			double y = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockPosition()).getY();
			if (Math.abs(y - getY()) > 6) y = getY();
			for (int i = 0; i < 48; i++) {
				double a = i * Math.PI / 24;
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(a) * 5, y + 0.2, getZ() + Math.sin(a) * 5, 1, 0.05, 0, 0.05, 0.02);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, getX() + Math.cos(a) * 3, y + 0.2, getZ() + Math.sin(a) * 3, 1, 0.1, 0, 0.1, 0.02);
			}
			level.sendParticles(ParticleTypes.EXPLOSION, getX(), y + 0.5, getZ(), 6, 2.5, 0.2, 2.5, 0);
			playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2f, 0.6f);
			for (LivingEntity e : victims(level, 5.2)) {
				if (Math.abs(e.getY() - getY()) > 5) continue;
				if (e.hurtServer(level, level.damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE))) {
					Vec3 away = e.position().subtract(position()).horizontal().normalize();
					e.push(away.x * 0.9, 0.55, away.z * 0.9);
				}
			}
		}
		if (attackTime >= SLAM_END) setAttack(NONE);
	}

	/** До BEAM_AIM целится, потом бьёт туда, где цель стояла: от луча можно уйти. */
	private void beam(ServerLevel level, LivingEntity target) {
		if (attackTime <= BEAM_AIM) aim = target.position().add(0, 1, 0);
		Vec3 from = position().add(0, 3.4, 0).add(getLookAngle().horizontal().normalize()), line = aim.subtract(from);
		double length = Math.min(line.length() + 3, 48);
		Vec3 dir = line.normalize();
		if (attackTime % 3 == 0 && attackTime < BEAM_HIT) {
			for (double d = 0; d < length; d += 1.2) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x + dir.x * d, from.y + dir.y * d, from.z + dir.z * d, 1, 0, 0, 0, 0);
		}
		if (attackTime == BEAM_HIT) {
			for (double d = 0; d < length; d += 0.4) {
				level.sendParticles(ParticleTypes.END_ROD, true, false, from.x + dir.x * d, from.y + dir.y * d, from.z + dir.z * d, 2, 0.08, 0.08, 0.08, 0.02);
				if (d % 2 < 0.4) level.sendParticles(ParticleTypes.SONIC_BOOM, from.x + dir.x * d, from.y + dir.y * d, from.z + dir.z * d, 1, 0, 0, 0, 0);
			}
			playSound(SoundEvents.WARDEN_SONIC_BOOM, 2f, 1.3f);
			for (LivingEntity e : victims(level, 50)) {
				Vec3 rel = e.getBoundingBox().getCenter().subtract(from);
				double along = Math.clamp(rel.dot(dir), 0, length);
				if (rel.subtract(dir.scale(along)).length() < 1.25) e.hurtServer(level, level.damageSources().indirectMagic(this, this), 9f);
			}
		}
		if (attackTime >= BEAM_END) setAttack(NONE);
	}

	private void stars(ServerLevel level, boolean angry) {
		if (attackTime >= 12 && attackTime % (angry ? 5 : 8) == 0 && attackTime < 46) {
			List<ServerPlayer> players = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) < 40 * 40);
			for (ServerPlayer p : players) {
				BlockPos at = BlockPos.containing(p.getX() + random.triangle(0, 4), p.getY(), p.getZ() + random.triangle(0, 4));
				Starfall.launchAt(level, ground(level, at), position(), true);
			}
			playSound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 2f, 1.5f);
		}
		if (attackTime >= STARS_END) setAttack(NONE);
	}

	private static BlockPos ground(ServerLevel level, BlockPos pos) {
		BlockPos.MutableBlockPos p = pos.above(2).mutable();
		for (int i = 0; i < 8; i++) {
			BlockState below = level.getBlockState(p.below());
			if (below.isSolid()) break;
			p.move(0, -1, 0);
		}
		return p.immutable();
	}

	private List<LivingEntity> victims(ServerLevel level, double radius) {
		return level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 6, radius),
			e -> e instanceof Player && e.isAlive() && e.distanceToSqr(getX(), e.getY(), getZ()) < radius * radius);
	}

	private void leave(ServerLevel level) {
		level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 3, getZ(), 200, 1, 2, 1, 0.3);
		level.getPlayers(p -> p.distanceToSqr(this) < 200 * 200).forEach(p -> p.sendSystemMessage(Component.translatable("msg.skyshards.keeper.leave").withStyle(ChatFormatting.GRAY)));
		discard();
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		List<ServerPlayer> heroes = level.getPlayers(p -> !p.isSpectator() && p.distanceToSqr(this) < 80 * 80);
		int count = Math.max(1, heroes.size());
		// каждому своё сердце, чтобы не делить
		for (int i = 0; i < count; i++) spawnAtLocation(level, new ItemStack(ModContent.COMET_HEART));
		spawnAtLocation(level, new ItemStack(ModContent.STAR_SHARD, 10 + 6 * count));
		for (ServerPlayer p : heroes) {
			SkyShards.award(p, "keeper");
			p.sendSystemMessage(Component.translatable("msg.skyshards.keeper.dead").withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 3, getZ(), 2, 1, 1, 1, 0);
		level.sendParticles(ParticleTypes.END_ROD, true, true, getX(), getY() + 3, getZ(), 400, 1, 2, 1, 0.6);
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.AMETHYST_BLOCK_CHIME;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.END_PORTAL_SPAWN;
	}
}
