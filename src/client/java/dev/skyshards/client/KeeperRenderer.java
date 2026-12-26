package dev.skyshards.client;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.skyshards.KeeperEntity;
import dev.skyshards.SkyShards;
import org.joml.Matrix4f;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Собирает Хранителя из восьми моделей, сделанных в Blender, и двигает их. */
public class KeeperRenderer extends EntityRenderer<KeeperEntity, KeeperRenderer.State> {
	private enum Part {
		HEAD("keeper_head", 0, 4.875f, -0.125f), TORSO("keeper_torso", 0, 3.125f, 0), ARM_L("keeper_arm_l", -1.625f, 3.4688f, 0), ARM_R("keeper_arm_r", 1.625f, 3.4688f, 0),
		FIST_L("keeper_fist_l", -1.875f, 1.5f, -0.1875f), FIST_R("keeper_fist_r", 1.875f, 1.5f, -0.1875f), TAIL("keeper_tail", 0, 1.375f, 0.125f), HALO("keeper_halo", 0, 4.875f, 0.6875f);

		private final String model;
		private ItemStack stack;
		final float x, y, z;

		Part(String model, float x, float y, float z) {
			this.model = model;
			this.x = x;
			this.y = y;
			this.z = z;
		}

		/** Создаётся при первой отрисовке: при загрузке ресурсов предметы ещё не готовы. */
		ItemStack stack() {
			if (stack == null) {
				stack = new ItemStack(Items.STICK);
				stack.set(DataComponents.ITEM_MODEL, SkyShards.id(model));
			}
			return stack;
		}
	}

	private static final Part[] PARTS = Part.values();
	private final ItemModelResolver models;

	public KeeperRenderer(EntityRendererProvider.Context context) {
		super(context);
		models = context.getItemModelResolver();
		shadowRadius = 1.6f;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(KeeperEntity entity, State state, float partial) {
		super.extractRenderState(entity, state, partial);
		state.yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
		state.pitch = entity.getViewXRot(partial);
		state.attack = entity.attack();
		state.time = entity.attackTime + partial;
		state.hurt = entity.hurtTime > 0;
		state.death = entity.deathTime > 0 ? entity.deathTime + partial : 0;
		for (Part part : PARTS) models.updateForNonLiving(state.parts[part.ordinal()], part.stack(), ItemDisplayContext.NONE, entity);
	}

	private static float ramp(float t, float from, float to) {
		float k = Mth.clamp((t - from) / (to - from), 0, 1);
		return k * k * (3 - 2 * k);
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.mulPose(new Matrix4f().rotationY((180 - s.yaw) * Mth.DEG_TO_RAD));
		int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(s.hurt || s.death > 0));
		float age = s.ageInTicks, spread = s.death * 0.12f;
		for (Part part : PARTS) {
			float x = part.x, y = part.y, z = part.z, rx = 0, ry = 0, rz = 0;
			float side = Math.signum(part.x);
			boolean fist = part == Part.FIST_L || part == Part.FIST_R, arm = part == Part.ARM_L || part == Part.ARM_R;
			y += Mth.sin(age * 0.07f + part.ordinal() * 0.9f) * (part == Part.TORSO ? 0.05f : 0.10f);
			if (part == Part.HEAD) rx = -s.pitch * 0.6f * Mth.DEG_TO_RAD;
			if (part == Part.HALO) rz = age * 0.02f + (s.attack == KeeperEntity.STARS ? s.time * 0.12f : 0);
			if (part == Part.TAIL) rx = 0.12f + Mth.sin(age * 0.09f) * 0.08f;
			if (arm || fist) rz = side * (0.10f + Mth.sin(age * 0.06f) * 0.03f);
			switch (s.attack) {
				case KeeperEntity.SLAM -> {
					// замах вверх и резкий удар в землю
					float up = ramp(s.time, 0, 15) * (1 - ramp(s.time, KeeperEntity.SLAM_HIT - 4, KeeperEntity.SLAM_HIT));
					float down = ramp(s.time, KeeperEntity.SLAM_HIT - 4, KeeperEntity.SLAM_HIT) * (1 - ramp(s.time, KeeperEntity.SLAM_HIT + 6, KeeperEntity.SLAM_END));
					if (fist) {
						y += up * 3.6f - down * 1.35f;
						z -= up * 0.4f + down * 1.5f;
						x -= side * down * 0.5f;
					}
					if (arm) {
						y += up * 0.7f;
						rx += up * -0.5f + down * 0.5f;
					}
					if (part == Part.HEAD || part == Part.TORSO) rx += up * 0.18f - down * 0.22f;
				}
				case KeeperEntity.BEAM -> {
					// кулаки сходятся перед кристаллом на груди
					float hold = ramp(s.time, 0, 16) * (1 - ramp(s.time, KeeperEntity.BEAM_HIT + 3, KeeperEntity.BEAM_END));
					float shake = s.time < KeeperEntity.BEAM_HIT ? Mth.sin(s.time * 2.6f) * 0.03f * hold : 0;
					if (fist) {
						y += hold * 1.5f + shake;
						z -= hold * 1.7f;
						x -= side * hold * 0.55f;
						ry += side * hold * 0.5f;
					}
					if (part == Part.TORSO) z += hold * 0.2f;
				}
				case KeeperEntity.STARS -> {
					float raise = ramp(s.time, 0, 12) * (1 - ramp(s.time, KeeperEntity.STARS_END - 8, KeeperEntity.STARS_END));
					if (fist) {
						y += raise * 3.4f;
						x += side * raise * 0.6f;
						rz += side * raise * 2.6f;
					}
					if (arm) rz += side * raise * 0.9f;
					if (part == Part.HEAD) rx += raise * 0.35f;
				}
				default -> {
				}
			}
			if (spread > 0) {                                        // рассыпается на осколки
				x += (side == 0 ? Mth.sin(part.ordinal() * 2f) : side) * spread;
				z += Mth.cos(part.ordinal() * 2f) * spread;
				rz += spread * 0.6f;
			}
			pose.pushPose();
			pose.translate(x, y, z);
			pose.mulPose(new Matrix4f().rotationZYX(rz, ry, rx));
			s.parts[part.ordinal()].submit(pose, collector, s.lightCoords, overlay, s.outlineColor);
			pose.popPose();
		}
		pose.popPose();
		super.submit(s, pose, collector, camera);
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState[] parts = new ItemStackRenderState[PARTS.length];
		float yaw, pitch, time, death;
		int attack;
		boolean hurt;

		State() {
			for (int i = 0; i < parts.length; i++) parts[i] = new ItemStackRenderState();
		}
	}
}
