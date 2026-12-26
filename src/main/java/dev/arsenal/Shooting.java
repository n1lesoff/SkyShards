package dev.arsenal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Серверная часть стрельбы: темп, патроны, попадания, перезарядка. */
public final class Shooting {
	private static final ResourceKey<DamageType> BULLET = ResourceKey.create(Registries.DAMAGE_TYPE, Arsenal.id("bullet"));
	private static final double RANGE = 220;
	/** Запас на задержку сети, в тиках. */
	private static final double LENIENCY = 3;
	private static final Map<UUID, State> STATES = new HashMap<>();

	private static final class State {
		double next;
		int reloadEnd = -1;
		int reloadLength;
		Gun reloadGun;
		int reloadSlot;
		boolean middlePlayed;
		int cycleAt = -1;
		String cycleSound;
	}

	private Shooting() {
	}

	private static State state(ServerPlayer player) {
		return STATES.computeIfAbsent(player.getUUID(), id -> new State());
	}

	public static boolean isReloading(ServerPlayer player) {
		return state(player).reloadEnd >= 0;
	}

	public static void fire(ServerPlayer player, float pitch, float yaw, boolean aiming) {
		ItemStack stack = player.getMainHandItem();
		Gun gun = GunItem.of(stack);
		if (gun == null || !player.isAlive() || player.isSpectator() || !Float.isFinite(pitch) || !Float.isFinite(yaw)) return;
		State state = state(player);
		int now = player.level().getServer().getTickCount(), loaded = GunItem.loaded(stack);
		if (state.reloadEnd >= 0) {
			if (!gun.loadsOneByOne() || loaded == 0) return;
			stopReload(player, state);
		}
		if (now < state.next - LENIENCY || loaded <= 0) return;
		state.next = Math.max(state.next, now - LENIENCY) + gun.delay;
		stack.set(ModItems.LOADED, loaded - 1);

		ServerLevel level = player.level();
		Vec3 eye = player.getEyePosition(), look = Vec3.directionFromRotation(Math.clamp(pitch, -90f, 90f), yaw);
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 muzzle = eye.add(look.scale(1.1)).add(right.scale(aiming ? 0 : 0.28)).add(0, aiming ? -0.12 : -0.24, 0);
		float spread = aiming ? gun.spreadAim : gun.spreadHip;
		if (player.isSprinting() || !player.onGround()) spread = spread * 1.5f + 0.4f;
		else if (player.isCrouching()) spread *= 0.65f;

		int[] result = {0};
		for (int i = 0; i < gun.pellets; i++) {
			Vec3 dir = scatter(level, look, spread);
			if (gun.shell != null) ShellEntity.launch(level, player, gun.shell, eye.add(look.scale(0.7)).add(right.scale(aiming ? 0 : 0.2)).add(0, -0.12, 0), dir);
			else bullet(level, player, gun, eye, dir, muzzle, result);
		}
		if (result[0] > 0) Net.send(player, new Net.Hit(result[0]));
		level.playSound(player, eye.x, eye.y, eye.z, ModSounds.shot(gun), SoundSource.PLAYERS, gun.volume, 0.96f + level.getRandom().nextFloat() * 0.08f);
		level.sendParticles(ParticleTypes.SMOKE, muzzle.x + look.x * 0.5, muzzle.y + look.y * 0.5, muzzle.z + look.z * 0.5, gun.shell != null || gun.pellets > 1 ? 8 : 2, 0.03, 0.03, 0.03, 0.01);
		if (gun.shell != null) level.sendParticles(ParticleTypes.CLOUD, eye.x - look.x, eye.y - look.y, eye.z - look.z, 8, 0.15, 0.15, 0.15, 0.05);
		if (gun.mode == Gun.Mode.BOLT || gun.mode == Gun.Mode.PUMP) {
			state.cycleAt = now + (gun.mode == Gun.Mode.BOLT ? 9 : 5);
			state.cycleSound = gun.mode == Gun.Mode.BOLT ? "bolt_cycle" : "pump";
		}
	}

	private static Vec3 scatter(ServerLevel level, Vec3 look, float degrees) {
		var random = level.getRandom();
		double angle = random.nextDouble() * Math.PI * 2, r = Math.tan(Math.toRadians(degrees)) * Math.sqrt(random.nextDouble());
		Vec3 side = Math.abs(look.y) > 0.99 ? new Vec3(1, 0, 0) : look.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(look);
		return look.add(side.scale(Math.cos(angle) * r)).add(up.scale(Math.sin(angle) * r)).normalize();
	}

	private static void bullet(ServerLevel level, ServerPlayer player, Gun gun, Vec3 eye, Vec3 dir, Vec3 muzzle, int[] result) {
		Vec3 end = eye.add(dir.scale(RANGE)), from = eye;
		BlockHitResult wall = null;
		boolean breaks = level.getGameRules().get(Arsenal.BREAK_BLOCKS);
		for (int i = 0; i < 48; i++) {
			BlockHitResult hit = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (hit.getType() == HitResult.Type.MISS) break;
			BlockPos pos = hit.getBlockPos();
			BlockState block = level.getBlockState(pos);
			boolean leaves = block.is(BlockTags.LEAVES), glass = block.getSoundType() == SoundType.GLASS && !block.hasBlockEntity() && block.getDestroySpeed(level, pos) >= 0 && block.getDestroySpeed(level, pos) < 1;
			if (glass && breaks && level.mayInteract(player, pos)) level.destroyBlock(pos, false, player);
			else if (!leaves) {
				wall = hit;
				break;
			}
			from = hit.getLocation().add(dir.scale(leaves ? 0.35 : 0.01));
		}
		if (wall != null) end = wall.getLocation();

		record Target(Entity entity, Vec3 point) {
		}
		List<Target> targets = new ArrayList<>();
		for (Entity e : level.getEntities(player, new AABB(eye, end).inflate(1), e -> e.isAlive() && e.isPickable() && !e.isSpectator() && e != player.getVehicle())) {
			AABB box = e.getBoundingBox().inflate(0.1);
			Vec3 point = box.contains(eye) ? eye : box.clip(eye, end).orElse(null);
			if (point != null) targets.add(new Target(e, point));
		}
		targets.sort(Comparator.comparingDouble(t -> t.point.distanceToSqr(eye)));
		float power = 1;
		int left = gun.pierce + 1;
		for (Target t : targets) {
			hurt(level, player, gun, t.entity, t.point, dir, eye, power, result);
			power *= 0.7f;
			if (--left <= 0) {
				end = t.point;
				wall = null;
				break;
			}
		}
		if (wall != null) impact(level, wall);
		Net.Tracer tracer = Net.Tracer.of(muzzle, end);
		for (ServerPlayer p : level.players()) {
			if (p.position().distanceToSqr(eye) < 160 * 160) Net.send(p, tracer);
		}
	}

	private static void hurt(ServerLevel level, ServerPlayer player, Gun gun, Entity entity, Vec3 point, Vec3 dir, Vec3 eye, float power, int[] result) {
		boolean head = entity instanceof LivingEntity && entity.getBbHeight() > 0.9f && point.y > entity.getY() + entity.getBbHeight() * 0.78;
		double distance = point.distanceTo(eye);
		float reach = gun.pellets > 1 ? 14 : gun.magazine > 0 && gun.scoped() ? 200 : 45;
		float falloff = distance <= reach ? 1 : (float) Math.max(gun.pellets > 1 ? 0.15 : 0.5, 1 - (distance - reach) / (reach * 2));
		float amount = gun.damage * power * falloff * (head ? (gun.scoped() ? 2.2f : 1.7f) : 1);
		DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BULLET), player);
		if (!entity.hurtServer(level, source, amount)) return;
		level.sendParticles(head ? ParticleTypes.CRIT : ParticleTypes.DAMAGE_INDICATOR, point.x, point.y, point.z, head ? 8 : 2, 0.1, 0.1, 0.1, 0.1);
		if (entity instanceof LivingEntity living) {
			double push = Math.min(0.5, gun.damage * 0.012) * (1 - living.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
			living.push(dir.x * push, 0.02, dir.z * push);
			result[0] = Math.max(result[0], living.isDeadOrDying() ? 3 : head ? 2 : 1);
		} else {
			result[0] = Math.max(result[0], 1);
		}
	}

	private static void impact(ServerLevel level, BlockHitResult hit) {
		BlockState block = level.getBlockState(hit.getBlockPos());
		if (block.isAir()) return;
		Vec3 p = hit.getLocation();
		var n = hit.getDirection();
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block), p.x + n.getStepX() * 0.05, p.y + n.getStepY() * 0.05, p.z + n.getStepZ() * 0.05, 7, 0.05, 0.05, 0.05, 0.1);
		level.sendParticles(ParticleTypes.SMOKE, p.x + n.getStepX() * 0.08, p.y + n.getStepY() * 0.08, p.z + n.getStepZ() * 0.08, 2, 0.02, 0.02, 0.02, 0.01);
		level.playSound(null, p.x, p.y, p.z, block.getSoundType().getBreakSound(), SoundSource.PLAYERS, 0.7f, 1.3f);
	}

	// ------------------------------------------------------------------ перезарядка

	public static void reload(ServerPlayer player) {
		ItemStack stack = player.getMainHandItem();
		Gun gun = GunItem.of(stack);
		State state = state(player);
		if (gun == null || state.reloadEnd >= 0 || !player.isAlive() || player.isSpectator() || GunItem.loaded(stack) >= gun.magazine) return;
		if (!player.hasInfiniteMaterials() && count(player, gun.ammo.get()) == 0) return;
		int now = player.level().getServer().getTickCount();
		state.reloadGun = gun;
		state.reloadSlot = player.getInventory().getSelectedSlot();
		state.reloadLength = gun.reloadTicks;
		state.reloadEnd = now + gun.reloadTicks;
		state.middlePlayed = false;
		state.cycleAt = -1;
		sound(player, gun.mechanism.start);
		Net.send(player, new Net.Reloading(gun.reloadTicks));
	}

	private static void stopReload(ServerPlayer player, State state) {
		state.reloadEnd = -1;
		Net.send(player, new Net.Reloading(0));
	}

	public static int count(ServerPlayer player, Item ammo) {
		Inventory inventory = player.getInventory();
		int n = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (s.getItem() == ammo) n += s.getCount();
		}
		return n;
	}

	private static int take(ServerPlayer player, Item ammo, int wanted) {
		if (player.hasInfiniteMaterials()) return wanted;
		Inventory inventory = player.getInventory();
		int got = 0;
		for (int i = 0; i < inventory.getContainerSize() && got < wanted; i++) {
			ItemStack s = inventory.getItem(i);
			if (s.getItem() != ammo) continue;
			int n = Math.min(wanted - got, s.getCount());
			s.shrink(n);
			got += n;
		}
		return got;
	}

	private static void sound(ServerPlayer player, String name) {
		if (name != null) player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.get(name), SoundSource.PLAYERS, 0.8f, 1f);
	}

	public static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		for (Iterator<Map.Entry<UUID, State>> it = STATES.entrySet().iterator(); it.hasNext();) {
			var entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null) {
				it.remove();
				continue;
			}
			State state = entry.getValue();
			if (state.next > now + 200) state.next = now;                    // другой мир: счётчик тиков начался заново
			if (state.cycleAt >= 0 && now >= state.cycleAt) {
				state.cycleAt = -1;
				if (GunItem.of(player.getMainHandItem()) != null) sound(player, state.cycleSound);
			}
			if (state.reloadEnd < 0) continue;
			ItemStack stack = player.getMainHandItem();
			Gun gun = GunItem.of(stack);
			if (gun != state.reloadGun || player.getInventory().getSelectedSlot() != state.reloadSlot || !player.isAlive() || state.reloadEnd > now + 400) {
				stopReload(player, state);
				continue;
			}
			if (!state.middlePlayed && now >= state.reloadEnd - state.reloadLength * (gun.loadsOneByOne() ? 0.75 : 0.5)) {
				state.middlePlayed = true;
				sound(player, gun.mechanism.middle);
			}
			if (now < state.reloadEnd) continue;
			state.reloadEnd = -1;
			int loaded = GunItem.loaded(stack), got = take(player, gun.ammo.get(), gun.loadsOneByOne() ? 1 : gun.magazine - loaded);
			stack.set(ModItems.LOADED, loaded + got);
			if (gun.loadsOneByOne()) {
				if (got > 0 && loaded + got < gun.magazine && (player.hasInfiniteMaterials() || count(player, gun.ammo.get()) > 0)) reload(player);
				else sound(player, "pump");
			} else {
				sound(player, gun.mechanism.end);
			}
		}
	}
}
