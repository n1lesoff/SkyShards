package dev.arsenal.client;

import com.mojang.blaze3d.platform.InputConstants;

import dev.arsenal.Arsenal;
import dev.arsenal.GunItem;
import dev.arsenal.ModItems;
import dev.arsenal.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;

import net.minecraft.client.KeyMapping;

public class ArsenalClient implements ClientModInitializer {
	public static KeyMapping reloadKey;

	@Override
	public void onInitializeClient() {
		reloadKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arsenal.reload", InputConstants.KEY_R, KeyMapping.Category.register(Arsenal.id("main"))));
		EntityRendererRegistry.register(ModItems.SHELL, ShellRenderer::new);
		ClientTickEvents.END_CLIENT_TICK.register(GunClient::tick);
		// с оружием в руке левая кнопка стреляет, а не бьёт и не ломает
		ClientPreAttackCallback.EVENT.register((mc, player, clicks) -> {
			if (GunItem.of(player.getMainHandItem()) == null) return false;
			if (clicks > 0) GunClient.click();
			return true;
		});
		ClientPlayNetworking.registerGlobalReceiver(Net.Reloading.TYPE, (p, context) -> GunClient.reloading(p.ticks()));
		ClientPlayNetworking.registerGlobalReceiver(Net.Hit.TYPE, (p, context) -> GunClient.hit(p.kind()));
		ClientPlayNetworking.registerGlobalReceiver(Net.Flash.TYPE, (p, context) -> GunClient.flash(p.power()));
		ClientPlayNetworking.registerGlobalReceiver(Net.Tracer.TYPE, (p, context) -> Tracers.add(p));
		LevelRenderEvents.COLLECT_SUBMITS.register(Tracers::render);
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (graphics, delta) -> {
			if (!GunHud.crosshair(graphics, delta)) vanilla.extractRenderState(graphics, delta);
		});
		HudElementRegistry.attachElementBefore(VanillaHudElements.HOTBAR, Arsenal.id("scope"), GunHud::scope);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Arsenal.id("ammo"), GunHud::ammo);
		HudElementRegistry.addLast(Arsenal.id("flash"), GunHud::flash);
	}
}
