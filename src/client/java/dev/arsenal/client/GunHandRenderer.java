package dev.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.arsenal.Gun;
import dev.arsenal.ModItems;
import org.joml.Matrix4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Оружие от первого лица. Модель смотрит на -Z, все точки заданы относительно рукоятки. */
public final class GunHandRenderer {
	private static final float SCALE = 0.62f, UNIT = SCALE / 16f;
	private static final ItemStackRenderState FLASH = new ItemStackRenderState();
	private static ItemStack flashStack;

	private GunHandRenderer() {
	}

	private static void rotate(PoseStack pose, float x, float y, float z) {
		pose.mulPose(new Matrix4f().rotationXYZ(x * Mth.DEG_TO_RAD, y * Mth.DEG_TO_RAD, z * Mth.DEG_TO_RAD));
	}

	private static float ramp(float t, float from, float to) {
		float k = Mth.clamp((t - from) / (to - from), 0, 1);
		return k * k * (3 - 2 * k);
	}

	public static void submit(Gun gun, ItemStackRenderState item, AvatarRenderState avatar, float side, float hidden, float partial, PoseStack pose, SubmitNodeCollector collector, int light) {
		if (GunClient.scoping()) return;                                   // в оптике рисуется накладка прицела
		Minecraft mc = Minecraft.getInstance();
		float aim = GunClient.aim(partial), kick = GunClient.kick(partial), sprint = GunClient.sprint(partial), t = GunClient.reload(partial);
		float reload = t < 0 ? 0 : ramp(t, 0, 0.18f) * (1 - ramp(t, 0.82f, 1));
		boolean pistol = gun.rearZ - gun.gripZ < 6 && gun.gripZ - gun.muzzleZ < 21;

		pose.pushPose();
		float x = Mth.lerp(aim, (pistol ? 0.24f : 0.27f) * side, 0), y = Mth.lerp(aim, pistol ? -0.27f : -0.30f, -(gun.sightY - gun.gripY) * UNIT);
		if (gun == Gun.PORCUPINE) {                                        // широкая установка, иначе закрывает пол-экрана
			x += 0.12f * side * (1 - aim);
			y -= 0.13f * (1 - aim);
		}
		float stock = Mth.clamp((gun.rearZ - gun.gripZ) * UNIT - 0.03f, 0.31f, 0.5f);       // приклад остаётся за камерой
		float z = pistol ? -0.62f - 0.04f * aim : -stock;
		pose.translate(x, y - hidden * 0.7f, z);
		pose.translate(-0.05f * sprint * side, -0.05f * sprint - 0.07f * reload, 0.05f * sprint + kick * (0.055f - 0.02f * aim));
		rotate(pose, kick * (4.5f - 2.8f * aim) - 30 * hidden - 14 * sprint + 16 * reload, side * (Mth.lerp(aim, 3.5f, 0) + 34 * sprint + 10 * reload), side * (-26 * reload + 6 * sprint));
		if (t >= 0) {                                                      // толчок, когда вставляют магазин
			float push = ramp(t, 0.46f, 0.52f) * (1 - ramp(t, 0.52f, 0.62f)) + ramp(t, 0.8f, 0.86f) * (1 - ramp(t, 0.86f, 0.94f)) * 0.7f;
			pose.translate(0, push * 0.035f, push * 0.02f);
		}

		if (!avatar.isInvisible) {
			// правая рука на рукоятке, левая на цевье; при перезарядке левая уходит за магазином
			float away = t < 0 ? 0 : ramp(t, 0.12f, 0.28f) * (1 - ramp(t, 0.42f, 0.52f)) + ramp(t, 0.52f, 0.62f) * (1 - ramp(t, 0.88f, 1)) * 0.25f;
			arm(mc, avatar, pose, collector, light, side, 0, -2.2f * UNIT, 1.5f * UNIT, -62, side * 16);
			arm(mc, avatar, pose, collector, light, -side, 0, (gun.foreY - gun.gripY - 1.4f) * UNIT - away * 0.42f, (gun.foreZ - gun.gripZ) * UNIT + away * 0.22f, -58, side * (pistol ? -24 : -30));
		}

		pose.scale(SCALE, SCALE, SCALE);
		pose.translate(0, (8 - gun.gripY) / 16f, (8 - gun.gripZ) / 16f);
		item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);

		if (GunClient.flashFrames > 0) {
			if (flashStack == null) flashStack = new ItemStack(ModItems.MUZZLE_FLASH);
			mc.getItemModelResolver().updateForNonLiving(FLASH, flashStack, ItemDisplayContext.NONE, mc.player);
			pose.translate(0, (gun.muzzleY - 8) / 16f, (gun.muzzleZ - 8) / 16f - 0.12f);
			rotate(pose, 0, 0, GunClient.flashRoll);
			float size = Mth.clamp(0.75f + gun.recoil * 0.16f, 0.8f, 1.7f);
			pose.scale(size, size, size);
			FLASH.submit(pose, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
		}
		pose.popPose();
	}

	private static void arm(Minecraft mc, AvatarRenderState avatar, PoseStack pose, SubmitNodeCollector collector, int light, float side, float x, float y, float z, float pitch, float yaw) {
		pose.pushPose();
		pose.translate(x, y, z);
		pose.mulPose(new Matrix4f().rotationYXZ(yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD, 0));
		pose.scale(0.62f, 0.72f, 0.62f);
		pose.translate(side * 6 / 16f, -11.5f / 16f, 0);
		var renderer = mc.getEntityRenderDispatcher().getRenderer(avatar);
		var skin = avatar.skin.body().texturePath();
		if (side > 0) renderer.renderRightHand(pose, collector, light, skin, avatar.showRightSleeve);
		else renderer.renderLeftHand(pose, collector, light, skin, avatar.showLeftSleeve);
		pose.popPose();
	}
}
