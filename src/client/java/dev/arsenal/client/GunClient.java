package dev.arsenal.client;

import dev.arsenal.Gun;
import dev.arsenal.GunItem;
import dev.arsenal.ModItems;
import dev.arsenal.ModSounds;
import dev.arsenal.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Состояние оружия у своего игрока: прицеливание, темп, отдача, анимации. */
public final class GunClient {
	private static float aim, aimO, kick, kickO, sprint, sprintO, bloom, pendingPitch, pendingYaw, recover;
	private static double time, next;
	private static boolean clicked, wasDown;
	private static int reloadLength, reloadAge = -1, emptyWait;
	private static Gun held;
	static int flashFrames;
	static float flashRoll;
	static int hitKind, hitAge = 100;
	static float blind;
	static int blindAge;

	private GunClient() {
	}

	private static boolean playing(Minecraft mc) {
		return mc.player != null && mc.player.isAlive() && !mc.player.isSpectator() && mc.gui.screen() == null;
	}

	static void click() {
		clicked = true;
	}

	static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		aimO = aim;
		kickO = kick;
		sprintO = sprint;
		time++;
		hitAge++;
		blindAge++;
		Tracers.tick();
		if (player == null) {
			held = null;
			return;
		}
		ItemStack stack = player.getMainHandItem();
		Gun gun = GunItem.of(stack);
		if (gun != held) {
			held = gun;
			aim = aimO = kick = kickO = 0;
			reloadAge = -1;
			next = time + 6;
			clicked = false;
		}
		boolean down = mc.options.keyAttack.isDown();
		if (gun == null) {
			wasDown = down;
			return;
		}
		if (flashFrames > 0) flashFrames--;
		if (reloadAge >= 0 && ++reloadAge > reloadLength) reloadAge = -1;
		if (emptyWait > 0) emptyWait--;
		boolean active = playing(mc), reloading = reloadAge >= 0;
		boolean wantAim = active && mc.options.keyUse.isDown() && (!reloading || gun.loadsOneByOne()) && !interacting(mc);
		aim = Mth.clamp(aim + (wantAim ? 0.22f : -0.26f) * (gun.scoped() ? 0.8f : 1f), 0, 1);
		sprint = Mth.clamp(sprint + (player.isSprinting() && aim == 0 && time > next + 4 && !reloading ? 0.2f : -0.34f), 0, 1);
		kick *= 0.55f;
		bloom *= 0.8f;
		if (active) {
			while (ArsenalClient.reloadKey.consumeClick()) reload();
			boolean press = clicked || down && !wasDown;
			if (gun.mode == Gun.Mode.AUTO ? down || press : press) shoot(mc, player, stack, gun);
		}
		clicked = false;
		wasDown = down;
		if (pendingPitch > 0.01f || Math.abs(pendingYaw) > 0.01f) {
			player.setXRot(Mth.clamp(player.getXRot() - pendingPitch * 0.6f, -90, 90));
			player.setYRot(player.getYRot() + pendingYaw * 0.6f);
			recover += pendingPitch * 0.6f * 0.45f;
			pendingPitch *= 0.4f;
			pendingYaw *= 0.4f;
		} else if (recover > 0.01f) {                                      // часть отдачи возвращается сама
			float back = Math.min(recover, 0.25f + recover * 0.2f);
			player.setXRot(Mth.clamp(player.getXRot() + back, -90, 90));
			recover -= back;
		}
	}

	private static void shoot(Minecraft mc, LocalPlayer player, ItemStack stack, Gun gun) {
		if (reloadAge >= 0 && !(gun.loadsOneByOne() && GunItem.loaded(stack) > 0)) return;
		int shots = 0;
		while (time >= next - 0.999 && shots < 3) {
			int loaded = GunItem.loaded(stack);
			if (loaded <= 0) {
				if (emptyWait == 0) {
					local(mc, "dry", 0.7f, 1);
					emptyWait = 8;
					reload();
				}
				return;
			}
			reloadAge = -1;
			player.setSprinting(false);
			ClientPlayNetworking.send(new Net.Fire(player.getXRot(), player.getYRot(), aim > 0.7f));
			stack.set(ModItems.LOADED, loaded - 1);
			local(mc, "shot_" + gun.id, 0.85f, 0.96f + player.getRandom().nextFloat() * 0.08f);
			next = Math.max(next, time) + gun.delay;
			shots++;
			kick = Math.min(1.6f, kick + 0.45f + gun.recoil * 0.16f);
			bloom = Math.min(3f, bloom + 0.35f + gun.recoil * 0.2f);
			float steady = (aim > 0.7f ? 0.75f : 1f) * (player.isCrouching() ? 0.75f : 1f);
			pendingPitch += gun.recoil * steady;
			pendingYaw += (player.getRandom().nextFloat() - 0.5f) * gun.recoil * 0.55f * steady;
			flashFrames = gun.shell == null ? 2 : 3;
			flashRoll = player.getRandom().nextFloat() * 90;
			if (gun.mode != Gun.Mode.AUTO) return;
		}
	}

	private static void reload() {
		if (reloadAge < 0) ClientPlayNetworking.send(new Net.Reload(true));
	}

	private static void local(Minecraft mc, String sound, float volume, float pitch) {
		mc.getSoundManager().play(new SimpleSoundInstance(ModSounds.get(sound), SoundSource.PLAYERS, volume, pitch, mc.player.getRandom(), mc.player.getX(), mc.player.getEyeY(), mc.player.getZ()));
	}

	static void reloading(int ticks) {
		reloadAge = ticks > 0 ? 0 : -1;
		reloadLength = ticks;
	}

	static void hit(int kind) {
		hitKind = kind;
		hitAge = 0;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) local(mc, kind == 3 ? "kill" : "hit", 0.5f, kind == 2 ? 1.35f : 1f);
	}

	static void flash(float power) {
		blind = Math.max(power, blindLeft());
		blindAge = 0;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && power > 0.2f) local(mc, "ringing", power * 0.6f, 1f);
	}

	static float blindLeft() {
		return blind * Mth.clamp(1.25f - blindAge / 90f, 0, 1);
	}

	/** Сундук, дверь или рычаг под прицелом: ПКМ открывает их, а не прицеливает. */
	public static boolean interacting(Minecraft mc) {
		if (aim > 0 || mc.level == null || !(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return false;
		var state = mc.level.getBlockState(hit.getBlockPos());
		var block = state.getBlock();
		return state.getMenuProvider(mc.level, hit.getBlockPos()) != null || block instanceof net.minecraft.world.level.block.DoorBlock || block instanceof net.minecraft.world.level.block.TrapDoorBlock
			|| block instanceof net.minecraft.world.level.block.FenceGateBlock || block instanceof net.minecraft.world.level.block.ButtonBlock || block instanceof net.minecraft.world.level.block.LeverBlock
			|| block instanceof net.minecraft.world.level.block.BedBlock;
	}

	public static Gun held() {
		return held;
	}

	public static float aim(float partial) {
		float a = Mth.lerp(partial, aimO, aim);
		return a * a * (3 - 2 * a);
	}

	static float kick(float partial) {
		return Mth.lerp(partial, kickO, kick);
	}

	static float sprint(float partial) {
		float a = Mth.lerp(partial, sprintO, sprint);
		return a * a * (3 - 2 * a);
	}

	static float bloom() {
		return bloom;
	}

	/** 0..1 или -1, если не перезаряжается. */
	static float reload(float partial) {
		return reloadAge < 0 ? -1 : Mth.clamp((reloadAge + partial) / reloadLength, 0, 1);
	}

	public static float zoom(float partial) {
		return held == null ? 1 : Mth.lerp(aim(partial), 1, held.zoom);
	}

	/** Только для автотеста: зафиксировать прицеливание. */
	public static boolean scoping() {
		return held != null && held.scoped() && aim > 0.85f;
	}
}
