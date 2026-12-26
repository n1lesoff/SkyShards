package dev.arsenal.client;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.arsenal.ModItems;
import dev.arsenal.ShellEntity;
import org.joml.Matrix4f;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class ShellRenderer extends EntityRenderer<ShellEntity, ShellRenderer.State> {
	private final ItemModelResolver models;
	private final Map<ShellEntity.Kind, ItemStack> stacks = new EnumMap<>(ShellEntity.Kind.class);

	public ShellRenderer(EntityRendererProvider.Context context) {
		super(context);
		models = context.getItemModelResolver();
	}

	private static Item model(ShellEntity.Kind kind) {
		return switch (kind) {
			case ROCKET -> ModItems.ROCKET;
			case MINI_ROCKET -> ModItems.MINI_ROCKET;
			case GRENADE -> ModItems.GRENADE_ROUND;
			case FLARE -> ModItems.FLARE_ROUND;
			case FRAG -> ModItems.FRAG;
			case SMOKE -> ModItems.SMOKE;
			case FIRE -> ModItems.FIRE_BOTTLE;
			case FLASH -> ModItems.FLASHBANG;
		};
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ShellEntity entity, State state, float partial) {
		super.extractRenderState(entity, state, partial);
		state.kind = entity.kind();
		state.yaw = Mth.rotLerp(partial, entity.yRotO, entity.getYRot());
		state.pitch = Mth.rotLerp(partial, entity.xRotO, entity.getXRot());
		state.still = entity.kind().bounces && entity.getDeltaMovement().horizontalDistanceSqr() < 0.0009;
		models.updateForNonLiving(state.item, stacks.computeIfAbsent(state.kind, k -> new ItemStack(model(k))), ItemDisplayContext.NONE, entity);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0, 0.15f, 0);
		boolean rocket = state.kind == ShellEntity.Kind.ROCKET || state.kind == ShellEntity.Kind.MINI_ROCKET;
		float scale = rocket ? 0.6f : 0.42f;
		pose.mulPose(new Matrix4f().rotationY((state.yaw + 180) * Mth.DEG_TO_RAD));
		if (rocket) pose.mulPose(new Matrix4f().rotationX(state.pitch * Mth.DEG_TO_RAD));
		else if (state.still) pose.mulPose(new Matrix4f().rotationZ(90 * Mth.DEG_TO_RAD));
		else pose.mulPose(new Matrix4f().rotationX(-state.ageInTicks * 0.55f));
		pose.scale(scale, scale, scale);
		state.item.submit(pose, collector, state.kind == ShellEntity.Kind.FLARE ? 0xF000F0 : state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		ShellEntity.Kind kind = ShellEntity.Kind.ROCKET;
		float yaw, pitch;
		boolean still;
	}
}
