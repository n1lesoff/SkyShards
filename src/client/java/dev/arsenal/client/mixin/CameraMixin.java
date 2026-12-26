package dev.arsenal.client.mixin;

import dev.arsenal.client.GunClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Camera;

@Mixin(Camera.class)
abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void arsenal$zoom(float partial, CallbackInfoReturnable<Float> cir) {
		float zoom = GunClient.zoom(partial);
		if (zoom > 1.001f) {
			double half = Math.toRadians(cir.getReturnValue()) / 2;
			cir.setReturnValue((float) Math.toDegrees(2 * Math.atan(Math.tan(half) / zoom)));
		}
	}
}
