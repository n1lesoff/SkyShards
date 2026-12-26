package dev.skyshards.client;

import dev.skyshards.ModContent;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class SkyShardsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModContent.METEOR, MeteorRenderer::new);
		EntityRendererRegistry.register(ModContent.KEEPER, KeeperRenderer::new);
	}
}
