package dev.arsenal.client.mixin;

import dev.arsenal.client.GunClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** В прицеле мышь медленнее, иначе через оптику не прицелиться. */
@Mixin(Entity.class)
abstract class TurnMixin {
	@ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private double arsenal$x(double value) {
		return value / arsenal$slow();
	}

	@ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private double arsenal$y(double value) {
		return value / arsenal$slow();
	}

	private double arsenal$slow() {
		return (Object) this == Minecraft.getInstance().player ? Math.max(1, GunClient.zoom(1) * 0.85) : 1;
	}
}
