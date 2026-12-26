package dev.arsenal.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.arsenal.Gun;
import dev.arsenal.GunItem;
import dev.arsenal.client.GunHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandsMixin {
	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void arsenal$gun(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack, float hidden,
		PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		Gun gun = GunItem.of(hands.mainHandItem);
		if (gun == null || player.avatarRenderState == null) return;
		if (hand == InteractionHand.MAIN_HAND) {
			GunHandRenderer.submit(gun, hands.mainHandRenderState, player.avatarRenderState, player.avatarRenderState.mainArm == HumanoidArm.RIGHT ? 1 : -1, hidden, partial, pose, collector, light);
		}
		ci.cancel();                                                       // вторая рука держит цевьё
	}
}
