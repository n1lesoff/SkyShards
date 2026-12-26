package dev.skyshards.client;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.skyshards.MeteorEntity;
import dev.skyshards.ModContent;
import org.joml.Quaternionf;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class MeteorRenderer extends EntityRenderer<MeteorEntity, MeteorRenderer.State> {
	private static final int FULL_BRIGHT = 0xF000F0;
	private final ItemModelResolver models;
	private final ItemStack rock = new ItemStack(ModContent.METEORITE_ITEM);

	public MeteorRenderer(EntityRendererProvider.Context context) {
		super(context);
		models = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(MeteorEntity entity, State state, float partial) {
		super.extractRenderState(entity, state, partial);
		state.scale = entity.isSmall() ? 0.7f : 2.6f;
		models.updateForNonLiving(state.item, rock, ItemDisplayContext.NONE, entity);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0, 0.6f, 0);
		pose.mulPose(new Quaternionf().rotationXYZ(state.ageInTicks * 0.21f, state.ageInTicks * 0.13f, state.ageInTicks * 0.17f));
		pose.scale(state.scale, state.scale, state.scale);
		state.item.submit(pose, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float scale = 1;
	}
}
