package dev.arsenal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Всё, что летит и взрывается: ракеты, гранаты, бутылки, сигнальный огонь. */
public class ShellEntity extends Projectile {
	/** fuse < 0: взрывается от удара. */
	public enum Kind {
		ROCKET(2.6f, 0.004f, 1f, -1, false, 4.2f), MINI_ROCKET(3.0f, 0.006f, 1f, -1, false, 2.4f), GRENADE(1.9f, 0.045f, 0.99f, -1, false, 3f), FLARE(1.7f, 0.03f, 0.95f, 700, false, 0),
		FRAG(1.0f, 0.05f, 0.98f, 55, true, 3.4f), SMOKE(0.95f, 0.05f, 0.98f, 30, true, 0), FIRE(0.95f, 0.05f, 0.99f, -1, false, 0), FLASH(1.0f, 0.05f, 0.98f, 32, true, 0);

		public final float speed, gravity, drag, power;
		public final int fuse;
		public final boolean bounces;

		Kind(float speed, float gravity, float drag, int fuse, boolean bounces, float power) {
			this.speed = speed;
			this.gravity = gravity;
			this.drag = drag;
			this.fuse = fuse;
			this.bounces = bounces;
			this.power = power;
		}
	}

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ShellEntity.class, EntityDataSerializers.INT);
	private static final int SMOKE_TIME = 340, LIFETIME = 800;
	private static final double SMOKE_RADIUS = 4;
	private int smoking;
	private Vec3 lastVelocity = Vec3.ZERO;

	public ShellEntity(EntityType<? extends ShellEntity> type, Level level) {
		super(type, level);
	}

	public static ShellEntity launch(ServerLevel level, Entity owner, Kind kind, Vec3 from, Vec3 dir) {
		ShellEntity shell = ModItems.SHELL.create(level, EntitySpawnReason.TRIGGERED);
		if (shell == null) return null;
		shell.entityData.set(KIND, kind.ordinal());
		shell.setOwner(owner);
		shell.snapTo(from);
		shell.setDeltaMovement(dir.scale(kind.speed));
		shell.face(dir);
		level.addFreshEntity(shell);
		return shell;
	}

	public Kind kind() {
		return Kind.values()[Math.floorMod(entityData.get(KIND), Kind.values().length)];
	}

	private void face(Vec3 v) {
		setYRot((float) Math.toDegrees(Math.atan2(v.x, v.z)));
		setXRot((float) Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
		yRotO = getYRot();
		xRotO = getXRot();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, 0);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 200 * 200;
	}

	@Override
	public void tick() {
		super.tick();
		Kind kind = kind();
		Vec3 v = getDeltaMovement();
		if (kind.bounces) {
			move(MoverType.SELF, v);
			bounce(v);
		} else {
			if (level() instanceof ServerLevel level) {
				HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
				if (hit.getType() != HitResult.Type.MISS) {
					setPos(hit.getLocation());
					strike(level, hit, v);
					return;
				}
			}
			setPos(position().add(v));
			setDeltaMovement(v.scale(isInWater() ? 0.7 : kind.drag));
			if (v.lengthSqr() > 0.01) updateRotation();
		}
		double gravity = kind.gravity;
		if (kind == Kind.FLARE && getDeltaMovement().y < 0) {
			gravity = 0.004;                                                 // дальше спускается на парашюте
			setDeltaMovement(getDeltaMovement().multiply(0.9, 1, 0.9));
		}
		setDeltaMovement(getDeltaMovement().add(0, -gravity, 0));
		if (level() instanceof ServerLevel level) serverTick(level, kind);
	}

	private void bounce(Vec3 before) {
		Vec3 after = getDeltaMovement();
		double x = before.x, y = before.y, z = before.z;
		boolean hit = false;
		if (Math.abs(after.x - before.x) > 1e-5) {
			x = -x * 0.45;
			hit = true;
		}
		if (Math.abs(after.z - before.z) > 1e-5) {
			z = -z * 0.45;
			hit = true;
		}
		if (Math.abs(after.y - before.y) > 1e-5) {
			y = Math.abs(y) < 0.12 ? 0 : -y * 0.38;
			x *= 0.7;
			z *= 0.7;
			hit = true;
		}
		setDeltaMovement(new Vec3(x, y, z).scale(kind().drag));
		if (hit && before.length() > 0.2 && !level().isClientSide()) {
			level().playSound(null, getX(), getY(), getZ(), ModSounds.get("bounce"), SoundSource.PLAYERS, 0.8f, 0.9f + random.nextFloat() * 0.2f);
		}
	}

	private void serverTick(ServerLevel level, Kind kind) {
		if (smoking > 0) {
			smoke(level);
			return;
		}
		switch (kind) {
			case ROCKET, MINI_ROCKET -> {
				Vec3 back = getDeltaMovement().scale(-0.5);
				for (int i = 0; i < 4; i++) {
					double k = i / 4.0;
					trail(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, back.scale(k * 2), 1, 0.05);
					trail(level, ParticleTypes.FLAME, back.scale(k * 2), 1, 0.03);
				}
				if (tickCount % 10 == 1) level.playSound(null, getX(), getY(), getZ(), ModSounds.get("rocket_fly"), SoundSource.PLAYERS, 3f, 1f);
			}
			case GRENADE -> trail(level, ParticleTypes.SMOKE, Vec3.ZERO, 1, 0.01);
			case FIRE -> trail(level, ParticleTypes.FLAME, new Vec3(0, 0.3, 0), 1, 0.02);
			case FLARE -> flare(level);
			default -> {
			}
		}
		if (kind.fuse > 0 && tickCount >= kind.fuse) {
			switch (kind) {
				case FRAG -> explode(level);
				case SMOKE -> {
					smoking = SMOKE_TIME;
					level.playSound(null, getX(), getY(), getZ(), ModSounds.get("smoke"), SoundSource.PLAYERS, 1.5f, 1f);
				}
				case FLASH -> flash(level);
				default -> discard();
			}
		}
		if (tickCount > LIFETIME) discard();
	}

	private void trail(ServerLevel level, ParticleOptions particle, Vec3 offset, int count, double spread) {
		level.sendParticles(particle, true, true, getX() + offset.x, getY() + 0.15 + offset.y, getZ() + offset.z, count, spread, spread, spread, 0.005);
	}

	private void strike(ServerLevel level, HitResult hit, Vec3 velocity) {
		switch (kind()) {
			case ROCKET, MINI_ROCKET, GRENADE -> {
				if (hit instanceof EntityHitResult e) e.getEntity().hurtServer(level, damageSources().explosion(this, getOwner()), kind().power * 5);
				setPos(position().subtract(velocity.normalize().scale(0.3)));
				explode(level);
			}
			case FIRE -> burn(level);
			case FLARE -> {
				if (hit instanceof EntityHitResult e) {
					e.getEntity().hurtServer(level, damageSources().explosion(this, getOwner()), 5);
					e.getEntity().igniteForSeconds(6);
				}
				setDeltaMovement(Vec3.ZERO);
				if (hit.getType() == HitResult.Type.BLOCK && tickCount < kind().fuse - 100) tickCount = kind().fuse - 100;
				if (hit.getType() == HitResult.Type.ENTITY) discard();
			}
			default -> discard();
		}
	}

	private void explode(ServerLevel level) {
		boolean breaks = level.getGameRules().get(Arsenal.BREAK_BLOCKS);
		level.playSound(null, getX(), getY(), getZ(), ModSounds.get("explosion"), SoundSource.PLAYERS, 5 + kind().power, 0.9f + random.nextFloat() * 0.2f);
		level.explode(this, getX(), getY() + 0.1, getZ(), kind().power, false, breaks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, true, false, getX(), getY() + 0.5, getZ(), 30, 1, 0.8, 1, 0.05);
		level.sendParticles(ParticleTypes.FLAME, true, false, getX(), getY() + 0.5, getZ(), 25, 0.4, 0.4, 0.4, 0.12);
		discard();
	}

	private void burn(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), ModSounds.get("ignite"), SoundSource.PLAYERS, 2f, 0.9f);
		level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.3, getZ(), 70, 1.4, 0.3, 1.4, 0.06);
		if (level.getGameRules().get(Arsenal.BREAK_BLOCKS)) {
			for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-3, -2, -3), blockPosition().offset(3, 2, 3))) {
				double d = pos.distToCenterSqr(position());
				if (d < 10.5 && random.nextDouble() < 1.1 - d * 0.07 && level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
					&& (!(getOwner() instanceof ServerPlayer p) || level.mayInteract(p, pos))) {
					level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
				}
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.2))) {
			if (e.hurtServer(level, damageSources().explosion(this, getOwner()), 3)) e.igniteForSeconds(8);
		}
		discard();
	}

	private void flash(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), ModSounds.get("flashbang"), SoundSource.PLAYERS, 5f, 1f);
		level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.3, getZ(), 40, 0.1, 0.1, 0.1, 0.4);
		level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 1, 0, 0, 0, 0);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(16))) {
			double d = e.distanceTo(this);
			if (d > 16 || !e.hasLineOfSight(this)) continue;
			if (e instanceof ServerPlayer p) {
				Vec3 to = position().subtract(p.getEyePosition()).normalize();
				float power = (float) Math.clamp(1.25 - d / 16, 0, 1) * (p.getLookAngle().dot(to) > 0.2 ? 1f : 0.35f);
				Net.send(p, new Net.Flash(power));
			} else if (e instanceof Mob mob) {
				int time = (int) (140 * (1.2 - d / 16));
				mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, time, 4));
				mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, time, 2));
				mob.setTarget(null);
			}
		}
		discard();
	}

	private void smoke(ServerLevel level) {
		if (--smoking <= 0) {
			discard();
			return;
		}
		double grow = Math.min(1, (SMOKE_TIME - smoking) / 40.0) * SMOKE_RADIUS;
		if (smoking > 60) {
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, false, getX(), getY() + 1.2, getZ(), 7, grow * 0.45, 0.8, grow * 0.45, 0.004);
			level.sendParticles(ParticleTypes.CLOUD, true, false, getX(), getY() + 1, getZ(), 5, grow * 0.45, 0.7, grow * 0.45, 0.01);
		}
		if (smoking % 10 != 0) return;
		// мобы не видят сквозь дым
		AABB cloud = AABB.ofSize(position().add(0, 1.2, 0), grow * 2, 4, grow * 2);
		for (Mob mob : level.getEntitiesOfClass(Mob.class, cloud.inflate(24))) {
			LivingEntity target = mob.getTarget();
			if (target == null || mob.distanceToSqr(target) < 9) continue;
			if (cloud.contains(target.getEyePosition()) || cloud.contains(mob.getEyePosition()) || cloud.clip(mob.getEyePosition(), target.getEyePosition()).isPresent()) mob.setTarget(null);
		}
	}

	private void flare(ServerLevel level) {
		level.sendParticles(new DustParticleOptions(0xFF3020, 3f), true, true, getX(), getY(), getZ(), 4, 0.12, 0.12, 0.12, 0);
		level.sendParticles(ParticleTypes.LAVA, true, true, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
		if (tickCount % 3 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, getX(), getY(), getZ(), 1, 0.05, 0.05, 0.05, 0.002);
		if (tickCount % 20 != 0 || tickCount < 20) return;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(48))) {
			if (e != getOwner()) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, true, false));
		}
	}
}
