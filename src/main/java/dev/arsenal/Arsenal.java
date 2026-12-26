package dev.arsenal;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

public class Arsenal implements ModInitializer {
	public static final String ID = "arsenal";
	/** Ломают ли блоки ракеты, гранаты и пули (стекло). */
	public static final GameRule<Boolean> BREAK_BLOCKS = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MISC).buildAndRegister(id("break_blocks"));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	@Override
	public void onInitialize() {
		ModSounds.init();
		ModItems.init();
		Net.init();
		ServerTickEvents.END_SERVER_TICK.register(Shooting::tick);
	}
}
