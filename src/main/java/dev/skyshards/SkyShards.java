package dev.skyshards;

import java.util.List;
import java.util.stream.IntStream;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

public class SkyShards implements ModInitializer {
	public static final String ID = "skyshards";
	private static final int JOURNAL_PAGES = 6;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	@Override
	public void onInitialize() {
		ModContent.init();
		ServerTickEvents.END_LEVEL_TICK.register(Starfall::tick);
		ServerPlayerEvents.JOIN.register(player -> {
			if (award(player, "root")) giveJournal(player);
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
			Commands.literal("skyshards").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("meteor").executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					if (Starfall.launch(player.level(), player)) return 1;
					c.getSource().sendFailure(Component.translatable("msg.skyshards.nowhere"));
					return 0;
				}))
				.then(Commands.literal("keeper").executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					return KeeperEntity.summon(player.level(), player.position().add(player.getLookAngle().horizontal().normalize().scale(9))) == null ? 0 : 1;
				}))
				.then(Commands.literal("journal").executes(c -> {
					giveJournal(c.getSource().getPlayerOrException());
					return 1;
				}))));
	}

	public static void giveJournal(ServerPlayer player) {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		List<Filterable<Component>> pages = IntStream.rangeClosed(1, JOURNAL_PAGES)
			.mapToObj(i -> Filterable.passThrough((Component) Component.translatable("journal.skyshards." + i))).toList();
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Sky Shards"), "***", 0, pages, true));
		book.set(DataComponents.CUSTOM_NAME, Component.translatable("journal.skyshards.title").withStyle(s -> s.withItalic(false)));
		if (!player.addItem(book)) player.spawnAtLocation(player.level(), book);
	}

	/** @return true, если достижение получено впервые */
	public static boolean award(ServerPlayer player, String name) {
		AdvancementHolder holder = player.level().getServer().getAdvancements().get(id(name));
		return holder != null && player.getAdvancements().award(holder, "done");
	}
}
