package dev.arsenal.client.mixin;

import dev.arsenal.GunItem;
import dev.arsenal.client.GunClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;

/** С оружием в руке ПКМ прицеливается и не ставит блоки из второй руки. */
@Mixin(Minecraft.class)
abstract class UseMixin {
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void arsenal$aim(CallbackInfo ci) {
		Minecraft mc = (Minecraft) (Object) this;
		if (mc.player != null && GunItem.of(mc.player.getMainHandItem()) != null && !GunClient.interacting(mc)) ci.cancel();
	}
}
